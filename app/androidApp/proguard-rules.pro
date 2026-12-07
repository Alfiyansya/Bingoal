# ML Kit builds its component registrars by reflection from manifest names; R8 full mode drops their
# no-arg constructors, and QR scanning and object detection then fail silently (Photos.android.kt).
-keep class com.google.mlkit.**Registrar { <init>(); }
