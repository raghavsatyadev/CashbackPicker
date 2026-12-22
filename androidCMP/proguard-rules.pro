# kotlinx.serialization keeps its generated serializers through its own consumer rules, which also
# covers the Nav3 @Serializable NavKeys saved by rememberNavBackStack. Manifest components
# (activity, tile service, widget receiver, notification listener, SMS receiver) are kept by AAPT;
# WorkManager and Koin ship their own consumer rules (Koin here uses no reflection).

# ML Kit finds its component registrars by class name from manifest meta-data and builds them
# with the no-arg constructor. R8 dropped those constructors (seen on the minified `benchmark`
# build: "Could not instantiate ...CommonComponentRegistrar"), which breaks QR-from-photo.
-keep class com.google.mlkit.**.*Registrar { <init>(); }
-keep class com.google.android.gms.internal.mlkit_vision_barcode.** { <init>(); }
# Google Code Scanner (GmsBarcodeScanningDelegateActivity) returns its result via onActivityResult
# / SafeParcelable; R8 stripping caused MlKitException(code=13, "Failed to scan code.") on Back.
-keep class com.google.mlkit.vision.codescanner.** { *; }
-keep class com.google.android.gms.internal.mlkit_code_scanner.** { *; }
-keep class com.google.mlkit.vision.barcode.common.** { *; }

# ML Kit GenAI Prompt (on-device AICore / Gemini Nano).
-keep class com.google.mlkit.genai.** { *; }
-dontwarn com.google.mlkit.genai.**

# PDFBox-Android + BouncyCastle (on-device encrypted PDF statement unlocking).
-keep class com.tom_roush.pdfbox.** { *; }
-keep class com.tom_roush.fontbox.** { *; }
-keep class com.tom_roush.harmony.** { *; }
-keep class org.bouncycastle.** { *; }
-dontwarn com.tom_roush.pdfbox.**
-dontwarn com.tom_roush.fontbox.**
-dontwarn org.bouncycastle.**
-dontwarn javax.naming.**
-dontwarn javax.security.**

# Guava (through CameraX) names a build-time-only annotation that is not on the classpath.
-dontwarn com.google.j2objc.annotations.ReflectionSupport*
