# V2Ray Connect — کلاینت اندرویدی V2Ray

یک برنامه‌ی کلاینت متن‌باز و مینیمال برای سرورهای V2Ray / Xray با هسته‌ی رسمی Xray، نوشته‌شده به زبان Kotlin و رابط کاربری فارسی (RTL) با پشتیبانی انگلیسی.

## امکانات

- **اتصال واقعی VPN** با سرویس `VpnService` اندروید + هسته‌ی Xray (کتابخانه‌ی `libv2ray` از مخزن 2dust/AndroidLibXrayLite)
- **پروتکل‌ها:** VMess و VLESS
- **حمل‌کننده‌ها (Transport):** TCP، WebSocket، gRPC
- **امنیت:** TLS و XTLS Reality (با فیلدهای pbk / sid / fingerprint)
- **افزودن سرور:**
  - فرم دستی کامل
  - اسکن QR کانفیگ
  - وارد کردن لینک `vmess://` و `vless://` از کلیپ‌بورد
  - کپی لینک کانفیگ برای اشتراک‌گذاری
- **تست تأخیر سرورها:** تست تک‌سرور و تست گروهی (زمان اتصال TCP واقعی)
- **رابط کاربری:** فارسی پیش‌فرض با RTL کامل، انگلیسی به‌صورت خودکار روی گوشی‌های انگلیسی
- نوتیفیکیشن وضعیت اتصال، طراحی مینیمال با Material 3

## ساختار پروژه

```
app/src/main/java/com/v2rayconnect/app/
├── App.kt                     # کلاس اپلیکیشن
├── data/
│   ├── Profile.kt             # مدل داده‌ی سرور
│   └── ProfileStore.kt        # ذخیره‌سازی پروفایل‌ها (SharedPreferences + JSON)
├── core/
│   ├── ConfigBuilder.kt       # ساخت کانفیگ JSON برای هسته‌ی Xray
│   ├── LinkParser.kt          # تبدیل لینک vmess:// / vless:// به پروفایل و برعکس
│   └── XrayCore.kt            # پوشه‌ی واحد فراخوانی‌های هسته (فقط این فایل به AAR وابسته است)
├── service/
│   └── XrayVpnService.kt      # سرویس VPN: ساخت TUN و اجرای هسته
├── ui/
│   ├── MainActivity.kt        # لیست سرورها + دکمه اتصال
│   ├── ServerAdapter.kt       # آداپتور لیست
│   └── ServerEditActivity.kt  # فرم افزودن/ویرایش سرور
└── util/
    └── PingTester.kt          # تست تأخیر TCP
```

## پیش‌نیازها

- Android Studio (Koala یا جدیدتر)
- JDK 17
- فایل `libv2ray.aar` (هسته‌ی Xray) — طبق فایل [BUILD_GUIDE.md](BUILD_GUIDE.md) تهیه و داخل `app/libs` قرار دهید

## کارهایی که پوشش داده نشده (برای توسعه بعدی)

- لینک‌های Subscription (بر اساس انتخاب شما فقط افزودن دستی پیاده‌سازی شد؛ ساختار `ProfileStore` آماده‌ی توسعه است)
- تقسیم ترافیک داخلی/خارجی با geoip/geosite
- آمار مصرف ترافیک (کلاس `XrayCore` قابل توسعه به `QueryAllOutboundTrafficStats` است)

## مجوزها

هسته‌ی Xray با پروژه‌ی AndroidLibXrayLite توزیع می‌شود (LGPL-3.0). این پروژه صرفاً یک کلاینت است؛ مسئولیت نحوه‌ی استفاده بر عهده‌ی کاربر است.
