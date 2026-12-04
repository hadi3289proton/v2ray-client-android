# راهنمای ساخت APK

## راه سریع — ساخت آنلاین با GitHub Actions (بدون نصب هیچ چیز)

پروژه یک workflow آماده دارد که **هسته‌ی Xray و APK را به‌صورت خودکار در ابر می‌سازد**:

1. یک حساب رایگان [github.com](https://github.com) بسازید و یک ریپوی جدید ایجاد کنید.
2. کل محتوای پوشه‌ی `v2ray-client-android` (شامل پوشه‌ی مخفی `.github`) را با git یا صفحه‌ی وب گیت‌هاب در ریپو push کنید.
3. در ریپو، تب **Actions** → روی workflow با نام **«Build APK»** → دکمه‌ی **Run workflow**.
4. حدود ۱۵ تا ۲۵ دقیقه صبر کنید؛ سپس از بخش **Artifacts** همان اجرا، فایل `V2RayConnect-debug-apk` را دانلود کنید.
5. فایل APK را روی گوشی منتقل و نصب کنید (نصب از منابع ناشناس را تأیید کنید).

نکته‌ها:
- خروجی، APK نسخه‌ی debug است که با کلید debug امضا شده و مستقیم قابل نصب است.
- اگر فایل `app/libs/libv2ray.aar` را خودتان در ریپو قرار داده باشید، workflow از آن استفاده می‌کند و ساخت سریع‌تر می‌شود.
- ورژن release با امضای شخصی، بعداً با گام ۴ پایین قابل انجام است.

## گام ۱ — نصب Android Studio

آخرین نسخه‌ی Android Studio را از [developer.android.com/studio](https://developer.android.com/studio) نصب کنید (به JDK 17 نیاز دارد که همراه استودیو نصب می‌شود).

## گام ۲ — قرار دادن هسته‌ی Xray (libv2ray.aar)

هسته‌ی Xray به زبان Go نوشته شده و به‌صورت فایل `libv2ray.aar` توزیع می‌شود. این فایل را باید جداگانه تهیه کنید:

**راه ساده:** فایل AAR را از صفحه‌ی [Releases مخزن 2dust/AndroidLibXrayLite](https://github.com/2dust/AndroidLibXrayLite/releases) دانلود کنید (نسخه‌ی جدید؛ کد پروژه با API جدید این کتابخانه نوشته شده است). اگر فایل در ریلیس نبود، از ریلیس‌های [v2rayNG](https://github.com/2dust/v2rayNG/releases) یا بیلدهای دیگر مخازن AndroidLibXrayLite استفاده کنید.

**راه دوم (ساخت خودتان):** نیاز به Go و gomobile دارد:

```bash
git clone https://github.com/2dust/AndroidLibXrayLite
cd AndroidLibXrayLite
gomobile init
go mod tidy -v
gomobile bind -v -androidapi 24 -trimpath \
  -ldflags='-s -w -buildid= -checklinkname=0' ./
# فایل libv2ray.aar ساخته می‌شود
```

سپس فایل `libv2ray.aar` را داخل پوشه‌ی `app/libs/` پروژه کپی کنید.

> ساخت یک task چک‌کننده در Gradle وجود دارد: اگر فایل نباشد، هنگام Build پیام فارسی خطا می‌بینید.

## گام ۳ — باز کردن پروژه

1. پوشه‌ی `v2ray-client-android` را در Android Studio باز کنید (File → Open).
2. اگر در پوشه‌ی ریشه فایل `gradlew` نیست، استودیو از Gradle داخلی خودش استفاده می‌کند؛ یا اگر Gradle جدا نصب دارید اجرا کنید:
   ```bash
   gradle wrapper --gradle-version 8.7
   ```
3. منتظر Sync شوید (اولین بار چند دقیقه طول می‌کشد و وابستگی‌ها دانلود می‌شوند).

## گام ۴ — Build

- **APK برای تست:** منوی `Build → Build Bundle(s) / APK(s) → Build APK(s)`؛ خروجی در `app/build/outputs/apk/debug/app-debug.apk`
- **APK امضاشده برای انتشار:** منوی `Build → Generate Signed Bundle / APK → APK` و ساخت/انتخاب keystore خودتان.

## نکات مهم

- **minSdk = 24** (اندروید ۷ به بالا) — هسته‌ی Xray با `-androidapi 24` ساخته می‌شود، پس از minSdk پایین‌تر استفاده نکنید.
- اولین اتصال، پنجره‌ی مجوز VPN سیستم را نشان می‌دهد؛ آن را تأیید کنید.
- اگر نسخه‌ی AAR شما قدیمی است و خطای کامپایل روی کلاس‌های `libv2ray` گرفتید، **فقط فایل `XrayCore.kt`** را مطابق API نسخه‌ی خودتان ویرایش کنید؛ بقیه‌ی پروژه به هسته وابسته نیست.
- برای تست روی شبیه‌ساز: ایمیج ARM64 (بدون Google APIs) توصیه می‌شود؛ بعضی شبیه‌سازهای x86 سرویس VPN را کامل اجرا نمی‌کنند.

## اشکال‌زدایی سریع

| خطا | راه‌حل |
| --- | --- |
| `فایل libs/libv2ray.aar پیدا نشد` | گام ۲ را انجام دهید |
| `Unresolved reference: libv2ray` | فایل AAR در جای درست نیست یا Sync انجام نشده |
| اتصال وصل می‌شود ولی اینترنت قطع است | آدرس/پورت/UUID سرور را با لینک اصلی مقایسه کنید؛ برای Reality کلید pbk الزامی است |
| روی اندروید ۱۳+ اعلان نشان داده نمی‌شود | مجوز نوتیفیکیشن را در اولین اتصال تأیید کنید |
