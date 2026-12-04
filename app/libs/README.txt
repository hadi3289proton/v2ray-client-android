فایل libv2ray.aar را داخل همین پوشه (app/libs) قرار دهید.

راه‌های تهیه:
1) ساده‌ترین راه: دانلود از صفحه‌ی Releases مخزن زیر:
   https://github.com/2dust/AndroidLibXrayLite/releases
   (فایل با نام libv2ray.aar؛ اگر در ریلیس موجود نبود از فایل‌های
   ریلیس پروژه v2rayNG یا نسخه‌های دیگر مخازن AndroidLibXrayLite
   استفاده کنید.)

2) ساخت خودتان (نیاز به Go و gomobile دارد):
   git clone https://github.com/2dust/AndroidLibXrayLite
   cd AndroidLibXrayLite
   gomobile init
   go mod tidy -v
   gomobile bind -v -androidapi 24 -trimpath \
     -ldflags='-s -w -buildid= -checklinkname=0' ./

توجه: کد این پروژه با API جدید کتابخانه نوشته شده است
(NewCoreController / StartLoop / StopLoop / checkVersionX /
measureOutboundDelay). اگر از نسخه‌ی قدیمی‌تر AAR استفاده می‌کنید و
خطای کامپایل گرفتید، فقط فایل
app/src/main/java/com/v2rayconnect/app/core/XrayCore.kt
را مطابق API نسخه‌ی خودتان ویرایش کنید.
