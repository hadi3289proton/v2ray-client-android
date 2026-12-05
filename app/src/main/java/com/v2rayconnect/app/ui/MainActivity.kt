package com.v2rayconnect.app.ui

import android.Manifest
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.v2rayconnect.app.App
import com.v2rayconnect.app.R
import com.v2rayconnect.app.core.LinkParser
import com.v2rayconnect.app.data.Profile
import com.v2rayconnect.app.data.ProfileStore
import com.v2rayconnect.app.databinding.ActivityMainBinding
import com.v2rayconnect.app.service.XrayVpnService
import com.v2rayconnect.app.util.PingTester
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var adapter: ServerAdapter
    private lateinit var store: ProfileStore

    private val vpnPermission =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) startVpnService()
            else Toast.makeText(this, R.string.toast_vpn_denied, Toast.LENGTH_SHORT).show()
        }

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
            // حتی اگر اجازه‌ی نوتیفیکیشن رد شود، اتصال ادامه پیدا می‌کند
            // (فقط نوتیفیکیشن وضعیت نمایش داده نمی‌شود)
            proceedConnect()
        }

    private val qrScanner =
        registerForActivityResult(ScanContract()) { result ->
            result.contents?.let { importLink(it) }
        }

    private val stateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == XrayVpnService.ACTION_STATE_CHANGED) {
                val state = intent.getStringExtra(XrayVpnService.EXTRA_STATE)
                if (state == XrayVpnService.STATE_ERROR) {
                    val msg = intent.getStringExtra(XrayVpnService.EXTRA_MESSAGE)
                    Toast.makeText(
                        this@MainActivity,
                        getString(R.string.toast_connect_failed, msg ?: ""),
                        Toast.LENGTH_LONG
                    ).show()
                }
                updateConnectionUi(state)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)

        store = ProfileStore(this)

        adapter = ServerAdapter(
            onSelect = { profile ->
                store.setSelectedId(profile.id)
                adapter.updateSelection(profile.id)
            },
            onPing = { position, profile -> testOne(position, profile) },
            onEdit = { profile ->
                val intent = Intent(this, ServerEditActivity::class.java)
                    .putExtra(ServerEditActivity.EXTRA_PROFILE_ID, profile.id)
                startActivity(intent)
            },
            onDelete = { profile -> confirmDelete(profile) },
            onShare = { profile -> shareLink(profile) }
        )
        binding.recyclerList.layoutManager = LinearLayoutManager(this)
        binding.recyclerList.adapter = adapter

        binding.btnConnect.setOnClickListener { onConnectClicked() }

        updateConnectionUi(XrayVpnService.currentState)
        refreshList()
    }

    override fun onStart() {
        super.onStart()
        ContextCompat.registerReceiver(
            this,
            stateReceiver,
            IntentFilter(XrayVpnService.ACTION_STATE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    override fun onStop() {
        super.onStop()
        runCatching { unregisterReceiver(stateReceiver) }
    }

    override fun onResume() {
        super.onResume()
        refreshList()
    }

    // ---------- menu ----------

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.menu_main, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_add -> {
                startActivity(Intent(this, ServerEditActivity::class.java))
                true
            }
            R.id.action_scan -> {
                val options = ScanOptions()
                    .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                    .setPrompt(getString(R.string.scan_prompt))
                    .setBeepEnabled(false)
                    .setOrientationLocked(true)
                qrScanner.launch(options)
                true
            }
            R.id.action_clipboard -> {
                val clip = getSystemService(ClipboardManager::class.java)?.primaryClip
                val text = clip?.getItemAt(0)?.text?.toString()
                if (text.isNullOrBlank()) {
                    Toast.makeText(this, R.string.toast_import_failed, Toast.LENGTH_SHORT).show()
                } else {
                    importLink(text)
                }
                true
            }
            R.id.action_test_all -> {
                testAll()
                true
            }
            R.id.action_crash_log -> {
                shareCrashLog()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    // ---------- connect / disconnect ----------

    private fun onConnectClicked() {
        when (XrayVpnService.currentState) {
            XrayVpnService.STATE_CONNECTED,
            XrayVpnService.STATE_CONNECTING -> stopVpn()
            else -> {
                if (store.selectedProfile() == null) {
                    Toast.makeText(this, R.string.toast_no_selection, Toast.LENGTH_SHORT).show()
                    return
                }
                if (Build.VERSION.SDK_INT >= 33 &&
                    checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED
                ) {
                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    proceedConnect()
                }
            }
        }
    }

    private fun proceedConnect() {
        val intent = VpnService.prepare(this)
        if (intent != null) vpnPermission.launch(intent) else startVpnService()
    }

    private fun startVpnService() {
        ContextCompat.startForegroundService(
            this,
            Intent(this, XrayVpnService::class.java).setAction(XrayVpnService.ACTION_CONNECT)
        )
    }

    private fun stopVpn() {
        startService(
            Intent(this, XrayVpnService::class.java)
                .setAction(XrayVpnService.ACTION_DISCONNECT)
        )
    }

    private fun updateConnectionUi(state: String?) {
        when (state) {
            XrayVpnService.STATE_CONNECTED -> {
                binding.tvStatus.text = getString(R.string.status_connected)
                binding.btnConnect.text = getString(R.string.btn_disconnect)
                binding.btnConnect.backgroundTintList =
                    android.content.res.ColorStateList.valueOf(getColor(R.color.ping_fail))
            }
            XrayVpnService.STATE_CONNECTING -> {
                binding.tvStatus.text = getString(R.string.status_connecting)
                binding.btnConnect.text = getString(R.string.btn_cancel)
                binding.btnConnect.backgroundTintList =
                    android.content.res.ColorStateList.valueOf(getColor(R.color.ping_warn))
            }
            else -> {
                binding.tvStatus.text = getString(R.string.status_disconnected)
                binding.btnConnect.text = getString(R.string.btn_connect)
                binding.btnConnect.backgroundTintList =
                    android.content.res.ColorStateList.valueOf(getColor(R.color.primary))
            }
        }
    }

    // ---------- ping ----------

    private fun testOne(position: Int, profile: Profile) {
        lifecycleScope.launch {
            val ms = PingTester.tcpPing(profile.address, profile.port)
            profile.testResultMs = ms ?: 0
            if (position >= 0 && position < adapter.items.size) {
                adapter.updateItem(position, profile)
            }
        }
    }

    private fun testAll() {
        val list = store.load()
        list.forEachIndexed { index, p ->
            lifecycleScope.launch {
                val ms = PingTester.tcpPing(p.address, p.port)
                p.testResultMs = ms ?: 0
                val pos = adapter.items.indexOfFirst { it.id == p.id }
                if (pos >= 0) adapter.updateItem(pos, p)
            }
        }
        Toast.makeText(this, R.string.toast_testing, Toast.LENGTH_SHORT).show()
    }

    // ---------- add / import / delete / share ----------

    private fun importLink(link: String) {
        val profile = LinkParser.parse(link)
        if (profile == null) {
            Toast.makeText(this, R.string.toast_import_failed, Toast.LENGTH_SHORT).show()
        } else {
            store.add(profile)
            refreshList()
            Toast.makeText(this, R.string.toast_imported, Toast.LENGTH_SHORT).show()
        }
    }

    private fun confirmDelete(profile: Profile) {
        AlertDialog.Builder(this)
            .setTitle(R.string.delete_confirm_title)
            .setMessage(R.string.delete_confirm_msg)
            .setPositiveButton(R.string.ok) { _, _ ->
                store.remove(profile)
                refreshList()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun shareLink(profile: Profile) {
        val link = LinkParser.toLink(profile)
        val clipboard = getSystemService(ClipboardManager::class.java)
        clipboard?.setPrimaryClip(ClipData.newPlainText("config", link))
        Toast.makeText(this, R.string.toast_copied, Toast.LENGTH_SHORT).show()
    }

    private fun shareCrashLog() {
        val log = App.readCrashLogFrom(this)
        if (log.isNullOrBlank()) {
            Toast.makeText(this, R.string.toast_no_crash_log, Toast.LENGTH_SHORT).show()
        } else {
            val send = Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, "V2Ray Connect crash report")
                .putExtra(Intent.EXTRA_TEXT, log.take(8000))
            startActivity(Intent.createChooser(send, getString(R.string.menu_crash_log)))
        }
    }

    private fun refreshList() {
        val list = store.load()
        val selected = store.selectedId()
        adapter.submit(list, selected)
        binding.tvEmpty.visibility =
            if (list.isEmpty()) android.view.View.VISIBLE else android.view.View.GONE
        binding.recyclerList.visibility =
            if (list.isEmpty()) android.view.View.GONE else android.view.View.VISIBLE
    }
}
