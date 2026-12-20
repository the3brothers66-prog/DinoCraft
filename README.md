# DinoCraft

Plugin dinosaurus untuk server Spigot / Paper / Purpur. Tanpa NMS, tanpa resource pack, jadi satu jar jalan di 1.16 sampai versi terbaru (termasuk 1.20.1).

## Fitur
- 5 dino bawaan: T-Rex, Velociraptor, Triceratops, Brachiosaurus, Compsognathus
- Spawn alami di dekat player (per biome, bobot spawn bisa diatur)
- Tiga perilaku: HOSTILE (nyerang), NEUTRAL (cuma balas kalau diserang), PASSIVE (jinak)
- Bar nyawa di atas nama dino, suara roar, drop custom, XP
- Telur dino (drop dari dino atau `/dino egg`), klik kanan di tanah untuk menetas
- Semua dino bisa ditambah/diubah lewat `config.yml`
- Hook `on-spawn-commands` untuk disambung ke ModelEngine / LibsDisguises / MythicMobs kalau mau model dino asli

## Build
Butuh JDK 17+ dan Maven.

```
mvn clean package
```

Hasilnya `target/DinoCraft-1.0.0.jar`. Taruh di folder `plugins/`, restart server.

## Command (permission `dinocraft.admin`, default OP)
| Command | Fungsi |
|---|---|
| `/dino list` | daftar dino |
| `/dino spawn <tipe> [jumlah]` | spawn dino di depan lu |
| `/dino egg <tipe> [jumlah] [player]` | kasih telur dino |
| `/dino clear` | hapus semua dino di world ini |
| `/dino reload` | reload config |

Permission `dinocraft.egg.use` (default semua player) untuk menetaskan telur.

## Catatan versi
- Dino memakai mob vanilla sebagai badan (Ravager, Husk, Iron Golem, Chicken), jadi tampilannya mob vanilla.
- `scale` (ukuran badan) cuma jalan di server 1.20.5+. Di 1.20.1 ukuran mengikuti mob aslinya.
- Kalau mob dasar tidak ada di versi server, plugin pakai pilihan berikutnya di list `base`.
- Untuk tampilan dino beneran, sambungkan ke plugin model lewat `on-spawn-commands` (placeholder: `{uuid} {id} {world} {x} {y} {z}`).
- Kalau `base` pakai ZOMBIE (fallback Husk), dino terbakar kena matahari.
