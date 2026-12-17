# Duvar Highlight & Parkour Mod (Minecraft 1.21.11 - Fabric)

Ekstra bağımlılık (**Mod Menu**, **YACL**, **Placeholder API**) gerektirmeden doğrudan **Fabric API** ile çalışan:
- **Üç renkli parlak blok kenar çizgisi (Block Highlight)**
- **Ctrl ile koşarak zıplarken yan duvara doğal 2-3 blokluk parkur tırmanışı**

## Kontroller
- **`V` Tuşu:** Otomatik duvar tırmanışını açıp kapatır.
- **`B` Tuşu:** Parlak blok kenar çizgilerini açıp kapatır.

### Renk Kılavuzu
- **Camgöbeği (Cyan):** O an baktığınız bloğun dış kenarı.
- **Sarı:** Yanınızdaki tırmanmaya uygun duvar bloğu.
- **Yeşil:** Zıpladığınızda bloğun konulacağı tam boşluk.

## Derleme
GitHub'a yüklediğinizde **Actions** sekmesinden otomatik `.jar` derlemesi çalışır. Yerel derleme için:
```bash
./gradlew build
```
Derlenen `.jar` dosyası `build/libs/` klasöründe oluşur.
