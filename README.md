# Tapsi Android Suite (TapsiStudio & TapsiLinkClient)

پروژه‌های آماده **Android Studio** برای ساخت و اجرای لایسنس تپسی، هماهنگ با بک‌اند `Tapsi_bot.py` روی:
`https://testtok-production12.up.railway.app`

## پروژه‌ها
1. **`TapsiStudio/`** (`ir.hyperlink.tapsi.studio` - v2.2):
   - ورود به حساب تپسی و سوپرمارکت، استخراج کوکی‌ها با حفظ دامنه دقیق (`.tapsi.cab`, `.tapsi.ir`, `.tapsi.markets`, `.tapsi.shop`) و `localStorage`، و صدور لایسنس با سهمیه همکار.
2. **`TapsiLinkClient/`** (`ir.hyperlink.tapsi.client` - v1.2):
   - دریافت نشست با کلید `TAPSI-...`، تزریق دقیق کوکی‌های هر دامنه (سازگار با فرمت جدید و قدیم)، بازیابی امن `localStorage`، پاک‌سازی زنجیره‌ای بدون تداخل، و انتخاب شهر پیش‌فرض GPS.

## نحوه بیلد در Android Studio
1. پروژه مورد نظر (`TapsiStudio` یا `TapsiLinkClient`) را با **Open** در Android Studio باز کنید.
2. منتظر اتمام Gradle Sync بمانید (`AGP 8.3.2` / `Gradle 8.7` / `Java 17`).
3. از منوی **Build → Build Bundle(s) / APK(s) → Build APK(s)** خروجی APK بگیرید.
