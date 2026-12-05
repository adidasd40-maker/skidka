# Правила ProGuard/R8 для МегаКарт.
# Модели Room и DTO импорта используют отражение минимально, но имена сохраняем
# для читаемости отчётов об ошибках.
-keep class ru.bereza.megakart.data.** { *; }
-keep class ru.bereza.megakart.importer.** { *; }

# ZXing генерирует коды без отражения, но имена классов полезны в стек-трейсах.
-keep class com.google.zxing.** { *; }

-dontwarn org.slf4j.**
