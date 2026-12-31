# BRouter crea i modelli di calcolo dal loro nome scritto nei profili
-keep class btools.** { *; }
-keep class com.google.android.filament.** { *; }
-keep class org.maplibre.** { *; }
# Android Auto ricostruisce le schermate dal nome delle classi e dei campi
-keep class androidx.car.app.** { *; }
-dontwarn java.lang.management.**
-dontwarn javax.**
