# Download VF

إصدار المصدر **0.5.0** — إضافة دعم YouTube مع الإبقاء على Facebook والمحرك الحالي yt-dlp.

## الفرع
`feature/youtube-support-0.5.0`

يحتوي هذا الفرع على أرشيف المصدر الأصلي كاملاً في `DownloadVF-0.5.0-source.tar.gz`. يقوم GitHub Actions بفكّه، ونشر ملفات المشروع في `project/`، ثم بناء APK تجريبي تلقائياً.

## APK
بعد نجاح سير العمل سيظهر ملف APK في Actions ضمن Artifact باسم `Download-VF-0.5.0-debug`.

## ملاحظات
- فرع `main` المستقر لم يتغير.
- لا يوجد محرك تنزيل جديد؛ يستخدم YouTube وFacebook محرك yt-dlp الموجود في التطبيق.
- لم يتم إنشاء APK موقّع للنشر حتى الآن.
