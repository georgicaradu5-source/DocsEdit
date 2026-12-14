# Reguli pentru micșorarea aplicației (R8).
# Păstrăm numele claselor, ca rapoartele de eroare să rămână ușor de citit.
-dontobfuscate

# Bibliotecile care citesc/scriu documente folosesc reflecție și resurse interne:
# le păstrăm întregi, ca să fim siguri că nu se strică nimic.
-keep class com.tom_roush.** { *; }
-keep class org.jsoup.** { *; }
-keep class com.mohamedrejeb.richeditor.** { *; }
-keep class com.editordocs.app.core.** { *; }

-dontwarn com.gemalto.jp2.**
-dontwarn org.bouncycastle.**
-dontwarn javax.**
-dontwarn java.awt.**
-dontwarn org.jspecify.**
-dontwarn com.google.re2j.**
-dontwarn org.slf4j.**
