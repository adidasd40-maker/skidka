# Иконки «СкидКа» для сайта

Все файлы — квадратные, с прозрачными углами (кремовый скруглённый квадрат внутри)
и **меньше 1 МБ каждый**. Исходник `1794361585203.png` весит 1,04 МБ и для сайта
не подходит — используйте файлы из этой папки.

| Файл | Размер | Вес | Куда |
|---|---|---|---|
| `icon-1024.png` | 1024×1024 | 103 КБ | карточка приложения, OG-картинка, лендинг |
| `icon-512.png` | 512×512 | 37 КБ | основной логотип на странице |
| `icon-256.png` | 256×256 | 14 КБ | карточки, списки |
| `icon-192.png` | 192×192 | 10 КБ | PWA-иконка |
| `apple-touch-icon-180.png` | 180×180 | 9 КБ | иконка на домашнем экране iOS |
| `favicon-64.png` | 64×64 | 3 КБ | современный favicon |
| `favicon-48.png` | 48×48 | 5 КБ | Windows/ярлыки |
| `favicon-32.png` | 32×32 | 2,5 КБ | классический favicon |
| `favicon-16.png` | 16×16 | 0,8 КБ | вкладка браузера |
| `icon-512.webp` | 512×512 | 32 КБ | если нужен WebP |
| `icon-1024.webp` | 1024×1024 | 69 КБ | OG-картинка в WebP |
| `icon-maskable-512.png` | 512×512 | 26 КБ | Android/PWA, контент в безопасной зоне 80 % |
| `icon-512-transparent.png` | 512×512 | 37 КБ | на цветном фоне (без кремовой подложки) |

## Как подключать на сайте

```html
<link rel="icon" type="image/png" sizes="32x32" href="/icons/favicon-32.png">
<link rel="icon" type="image/png" sizes="16x16" href="/icons/favicon-16.png">
<link rel="apple-touch-icon" sizes="180x180" href="/icons/apple-touch-icon-180.png">
<link rel="manifest" href="/site.webmanifest">

<!-- превью в мессенджерах и соцсетях -->
<meta property="og:image" content="https://ваш-сайт/icons/icon-1024.png">
<meta property="og:image:width" content="1024">
<meta property="og:image:height" content="1024">
```

`site.webmanifest`:

```json
{
  "name": "СкидКа",
  "short_name": "СкидКа",
  "icons": [
    { "src": "/icons/icon-192.png", "sizes": "192x192", "type": "image/png" },
    { "src": "/icons/icon-512.png", "sizes": "512x512", "type": "image/png" },
    { "src": "/icons/icon-maskable-512.png", "sizes": "512x512", "type": "image/png", "purpose": "maskable" }
  ],
  "theme_color": "#141416",
  "background_color": "#FCFCF1",
  "display": "standalone"
}
```

## Требования магазинов (для справки)

| Магазин | Формат | Требование |
|---|---|---|
| RuStore | PNG | 512×512, до 1 МБ |
| Google Play | PNG 512×512 | до 1 МБ, без прозрачности по краям |
| App Store | PNG 1024×1024 | без альфа-канала, без скруглений (система скругляет сама) |
| Яндекс.Карты / 2ГИС | PNG 512×512 | до 1 МБ |

Для App Store нужен вариант **без прозрачности**: возьмите `icon-1024.png` и
залейте кремовым фоном `#FCFCF1` — тогда альфа-канал исчезнет.

## Как получились маленькие файлы

PNG сжаты в палитру 256 цветов без дизеринга: средняя ошибка на канал — 0,24 из
255, визуально неотличимо, а вес `icon-1024.png` упал с 1061 КБ до 103 КБ.
WebP — ещё компактнее (69 КБ на 1024×1024).
