# PageWright release rules. Compose and AndroidX ship their own; add app rules here when needed.

# The reader Fragment is created by class name when the screen is rebuilt.
-keep class app.plainwright.page.reader.ReaderFragment { public <init>(); }
