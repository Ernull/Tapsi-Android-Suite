# Tapsi Android Suite (TapsiStudio & TapsiLinkClient)

پروژه‌های آماده **Android Studio** برای ساخت و اجرای لایسنس تپسی، هماهنگ با بک‌اند `Tapsi_bot.py` روی:
`https://testtok-production12.up.railway.app`

## پروژه‌ها
1. **`TapsiStudio/`** (`ir.hyperlink.tapsi.studio` - v2.3):
   - ورود به حساب تپسی و سوپرمارکت، استخراج دقیق کوکی‌های هر دامنه بدون تداخل در قالب استاندارد و سازگار با تمام کلاینت‌ها (`tapsi.cab` اول، سپس `tapsi.ir`، `tapsi.markets` و `tapsi.shop`) و `localStorage`، و صدور لایسنس با سهمیه همکار.
2. **`TapsiLinkClient/`** (`ir.hyperlink.tapsi.client` - v1.3):
   - دریافت نشست با کلید `TAPSI-...`، تزریق هوشمند کوکی‌ها (سازگار با فرمت استاندارد رشته‌ای، آبجکت JSON و آرایه JSON)، فیلتر کردن توکن‌های ناسازگار Cerberus/TapsiMarket روی `app.tapsi.cab`، پاک‌سازی زنجیره‌ای بدون تداخل، و انتخاب شهر پیش‌فرض GPS.

## نحوه بیلد در Android Studio
1. پروژه مورد نظر (`TapsiStudio` یا `TapsiLinkClient`) را با **Open** در Android Studio باز کنید.
2. منتظر اتمام Gradle Sync بمانید (`AGP 8.3.2` / `Gradle 8.7` / `Java 17`).
3. از منوی **Build → Build Bundle(s) / APK(s) → Build APK(s)** خروجی APK بگیرید.
