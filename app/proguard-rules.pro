# PageWright release rules. Compose and AndroidX ship their own; add app rules here when needed.

# The reader Fragment is created by class name when the screen is rebuilt.
-keep class app.plainwright.page.reader.ReaderFragment { public <init>(); }

# PdfBox-Android (Fill & sign). BouncyCastle is left out on purpose (see app/build.gradle.kts), and the JPEG 2000
# decoder is an optional extra PageWright doesn't ship. Fill & sign never opens PDFs that would need either.
-dontwarn org.bouncycastle.**
# Password-protected PDFs: the library makes the class that unlocks a file by looking up its constructor.
-keep class com.tom_roush.pdfbox.pdmodel.encryption.StandardSecurityHandler { <init>(...); }
-keep class com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy { <init>(...); }
-keep class com.tom_roush.pdfbox.pdmodel.encryption.PublicKeySecurityHandler { <init>(...); }
-dontwarn com.gemalto.jp2.**
