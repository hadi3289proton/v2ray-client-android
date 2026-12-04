package com.v2rayconnect.app.ui

import android.os.Bundle
import android.view.MenuItem
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.v2rayconnect.app.R
import com.v2rayconnect.app.core.LinkParser
import com.v2rayconnect.app.data.Profile
import com.v2rayconnect.app.data.ProfileStore
import com.v2rayconnect.app.databinding.ActivityServerEditBinding

class ServerEditActivity : AppCompatActivity() {

    private lateinit var binding: ActivityServerEditBinding
    private lateinit var store: ProfileStore
    private var editing: Profile? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityServerEditBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        store = ProfileStore(this)

        setupDropdowns()

        val profileId = intent.getStringExtra(EXTRA_PROFILE_ID)
        if (profileId != null) {
            editing = store.load().firstOrNull { it.id == profileId }
            editing?.let { fillForm(it) }
            title = getString(R.string.edit_title)
        } else {
            title = getString(R.string.add_title)
        }

        applyVisibility()

        binding.swTls.setOnCheckedChangeListener { _, _ -> applyVisibility() }
        binding.swReality.setOnCheckedChangeListener { _, _ -> applyVisibility() }

        binding.btnSave.setOnClickListener { save() }
        binding.btnShare.setOnClickListener {
            val p = collectProfile() ?: return@setOnClickListener
            val link = LinkParser.toLink(p)
            val clipboard = getSystemService(android.content.ClipboardManager::class.java)
            clipboard?.setPrimaryClip(
                android.content.ClipData.newPlainText("config", link)
            )
            Toast.makeText(this, R.string.toast_copied, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            finish()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    // ---------- dropdowns ----------

    private fun setupDropdowns() {
        binding.acProtocol.setSimpleItems(arrayOf("vless", "vmess"))
        binding.acNetwork.setSimpleItems(arrayOf("tcp", "ws", "grpc"))
        binding.acEncryptionVm.setSimpleItems(
            arrayOf("auto", "aes-128-gcm", "chacha20-poly1305", "none", "zero")
        )
        binding.acFlow.setSimpleItems(arrayOf("", "xtls-rprx-vision"))

        binding.acProtocol.setOnItemClickListener { _, _, _, _ -> applyVisibility() }
        binding.acNetwork.setOnItemClickListener { _, _, _, _ -> applyVisibility() }
    }

    // ---------- visibility rules ----------

    private fun applyVisibility() {
        val isVmess = binding.acProtocol.text.toString() == "vmess"
        val isVless = binding.acProtocol.text.toString() == "vless"
        val net = binding.acNetwork.text.toString()

        binding.tlAlterId.visibility = if (isVmess) android.view.View.VISIBLE else android.view.View.GONE
        binding.tlEncryptionVm.visibility = if (isVmess) android.view.View.VISIBLE else android.view.View.GONE
        binding.tlFlow.visibility = if (isVless) android.view.View.VISIBLE else android.view.View.GONE
        binding.swReality.visibility = if (isVless) android.view.View.VISIBLE else android.view.View.GONE

        binding.tlWsPath.visibility = if (net == "ws") android.view.View.VISIBLE else android.view.View.GONE
        binding.tlWsHost.visibility = if (net == "ws") android.view.View.VISIBLE else android.view.View.GONE
        binding.tlGrpc.visibility = if (net == "grpc") android.view.View.VISIBLE else android.view.View.GONE

        binding.tlSni.visibility =
            if (binding.swTls.isChecked || binding.swReality.isChecked) android.view.View.VISIBLE
            else android.view.View.GONE
        binding.tlFingerprint.visibility = if (binding.swReality.isChecked) android.view.View.VISIBLE else android.view.View.GONE
        binding.tlPbk.visibility = if (binding.swReality.isChecked) android.view.View.VISIBLE else android.view.View.GONE
        binding.tlSid.visibility = if (binding.swReality.isChecked) android.view.View.VISIBLE else android.view.View.GONE
    }

    // ---------- form <-> profile ----------

    private fun fillForm(p: Profile) {
        binding.etName.setText(p.name)
        binding.acProtocol.setText(p.protocol, false)
        binding.etAddress.setText(p.address)
        binding.etPort.setText(p.port.toString())
        binding.etUuid.setText(p.uuid)
        binding.etAlterId.setText(p.alterId.toString())
        binding.acEncryptionVm.setText(p.encryption.ifBlank { "auto" }, false)
        binding.acFlow.setText(p.flow, false)
        binding.acNetwork.setText(p.network, false)
        binding.etWsPath.setText(p.wsPath)
        binding.etWsHost.setText(p.wsHost)
        binding.etGrpc.setText(p.grpcServiceName)
        binding.swTls.isChecked = p.tls
        binding.swReality.isChecked = p.reality
        binding.etSni.setText(p.sni)
        binding.etFingerprint.setText(p.fingerprint.ifBlank { "chrome" })
        binding.etPbk.setText(p.publicKey)
        binding.etSid.setText(p.shortId)
        binding.swInsecure.isChecked = p.allowInsecure
    }

    private fun collectProfile(): Profile? {
        val protocol = binding.acProtocol.text.toString().ifBlank { "vless" }
        val address = binding.etAddress.text.toString().trim()
        val port = binding.etPort.text.toString().toIntOrNull() ?: 0
        val uuid = binding.etUuid.text.toString().trim()

        if (address.isBlank() || uuid.isBlank() || port !in 1..65535) {
            Toast.makeText(this, R.string.toast_invalid, Toast.LENGTH_SHORT).show()
            return null
        }

        val p = editing?.copy() ?: Profile(id = "")
        p.name = binding.etName.text.toString().trim()
        p.protocol = protocol
        p.address = address
        p.port = port
        p.uuid = uuid
        p.alterId = binding.etAlterId.text.toString().toIntOrNull() ?: 0
        p.encryption = if (protocol == "vmess")
            binding.acEncryptionVm.text.toString().ifBlank { "auto" }
        else "none"
        p.flow = binding.acFlow.text.toString().trim()
        p.network = binding.acNetwork.text.toString().ifBlank { "tcp" }
        p.wsPath = binding.etWsPath.text.toString().trim()
        p.wsHost = binding.etWsHost.text.toString().trim()
        p.grpcServiceName = binding.etGrpc.text.toString().trim()
        p.tls = binding.swTls.isChecked
        p.reality = binding.swReality.isChecked
        p.sni = binding.etSni.text.toString().trim()
        p.fingerprint = binding.etFingerprint.text.toString().trim().ifBlank { "chrome" }
        p.publicKey = binding.etPbk.text.toString().trim()
        p.shortId = binding.etSid.text.toString().trim()
        p.allowInsecure = binding.swInsecure.isChecked

        if (p.reality && p.publicKey.isBlank()) {
            Toast.makeText(this, R.string.toast_reality_pbk_required, Toast.LENGTH_SHORT).show()
            return null
        }
        return p
    }

    private fun save() {
        val p = collectProfile() ?: return
        if (editing != null) {
            store.update(p)
        } else {
            store.add(p)
        }
        Toast.makeText(this, R.string.toast_saved, Toast.LENGTH_SHORT).show()
        finish()
    }

    companion object {
        const val EXTRA_PROFILE_ID = "profile_id"
    }
}
