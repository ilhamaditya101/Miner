# Silverite Miner 2.0.0

Plugin Paper 1.20.1 (Java 17): mining, river washing, washing station, smelting.

## Status pengujian (baca dulu)

| Sudah dicek | Belum dicek |
|---|---|
| Source di-compile terhadap **stub API buatan sendiri** (sintaks dan konsistensi kode) | Compile terhadap library asli (Paper, ModelEngine, MMOItems, MythicLib, PlaceholderAPI) |
| 4 test logika (pointer, zona, rotasi, grid collision) dijalankan dengan pengganti JUnit | Gradle build, GitHub Actions, JUnit asli |
| Key pesan dan format YAML | Semua perilaku di dalam server, tampilan BetterHud, tampilan model |

JAR **belum dibuat**. Build pertama terjadi di GitHub Actions; kalau gagal, kirim log errornya.

## Build

1. Upload **isi folder ini** ke root repository GitHub (termasuk folder tersembunyi `.github`).
2. Buka tab Actions, workflow **Build SilveriteMiner**.
3. Unduh artifact `SilveriteMiner` (berisi JAR).

`gradle-wrapper.jar` tidak disertakan; workflow membuatnya otomatis. Build lokal: `gradle wrapper && ./gradlew clean build`.

## Kebutuhan server

- Paper 1.20.1, Java 17 atau lebih baru.
- Wajib: ModelEngine (R4), MythicLib, MMOItems.
- Untuk HUD grafis: BetterHud **1.14.0 atau lebih lama** (1.14.1 ke atas tidak mendukung client 1.20.2 ke bawah) **dan PlaceholderAPI**. Cek juga versi Java yang diminta build BetterHud kamu.
- Tanpa keduanya plugin tetap jalan dengan HUD title + action bar.
- ItemsAdder opsional (item ItemsAdder dikenali lewat CustomModelData).

## Instalasi

1. Buat item MMOItems tipe `MATERIAL`: `SILVERITE_ORE`, `CLEAN_SILVERITE`, `SILVERITE_INGOT` (atau ubah ID di `config.yml` dan `rewards.yml`).
2. Salin `modelengine/blueprints/*.bbmodel` ke `plugins/ModelEngine/blueprints/`, jalankan `/meg reload`, lalu pasang resource pack ModelEngine ke pemain (gabungkan lewat ItemsAdder jika dipakai).
3. Taruh JAR di `plugins/`, restart.
4. HUD: file disalin otomatis ke `plugins/BetterHud/`. Jalankan `/betterhud reload` lalu `/miner reload`. Jika HUD tidak muncul, tambahkan `silverite_hud` ke `default-hud` di config BetterHud, atau sementara pakai `hud.mode: actionbar`.
5. `/miner pickaxe`, klik pickaxe di inventory, **SIMPAN**.
6. `/miner spawn ore|station|smelter` (berdiri di tanah, depan model menghadap kamu).
7. `/miner wand`, klik kiri dan klik kanan pada dua sudut sungai.

## Command dan permission

| Command | Fungsi | Permission |
|---|---|---|
| `/miner` | bantuan | - |
| `/miner spawn <ore\|station\|smelter>` | pasang objek | `silveriteminer.spawn` |
| `/miner pickaxe` | atur pickaxe | `silveriteminer.pickaxe` |
| `/miner wand` | tandai washing zone | `silveriteminer.wand` |
| `/miner remove` | hapus objek / zona yang dilihat | `silveriteminer.remove` |
| `/miner reload` | muat ulang config | `silveriteminer.reload` |

`silveriteminer.admin` (default OP) mencakup semuanya. Pemain biasa tidak butuh permission untuk bermain.

## Cara main

- **Mining:** pegang pickaxe terdaftar, klik kanan Ore Chunk.
- **River washing:** bawa Silverite Ore, sneak + klik kanan air di washing zone.
- **Station / smelter:** klik kanan, masukkan bahan, tekan PROSES.
- **Minigame:** klik kiri saat pointer merah di zona biru. Setelah jumlah hit terpenuhi, jangan bergerak sampai bar selesai.

Perilaku ini mengikuti video referensi. Untuk versi sederhana (sekali hit, reward langsung): `hits: 1` dan `channel-seconds: 0`.

Bahan tetap di inventory selama minigame dan baru dikonsumsi saat berhasil. Item di GUI dikembalikan saat GUI ditutup.

## Konfigurasi

| File | Isi |
|---|---|
| `config.yml` | minigame, hit, bahan input, aturan gagal, HUD |
| `rewards.yml` | reward tiap aktivitas (boleh lebih dari satu) |
| `models.yml` | model ID, skala, offset visual, collision |
| `stations.yml` | judul dan slot GUI, kapasitas |
| `zones.yml` | aturan washing zone |
| `messages.yml` | teks |

## Model BBModel

Model asli kamu sudah dikonversi ke format Generic, dipusatkan, dan diberi bone `hitbox`:

| Blueprint | Sumber | Ukuran (blok) |
|---|---|---|
| `silverite_ore` | `iron.bbmodel` (diperbesar 2,5x) | 1,4 x 0,6 x 1,25 |
| `silverite_washing_station` | `washing_station.bbmodel` | 3 x 1,7 x 2,3 |
| `silverite_smelter` | `silverite_smeltery.bbmodel` | 3 x 3 x 3 |

Nama file = model ID. Tekstur station dan smelter 2048px: cukup berat untuk pemain HP; perkecil di Blockbench bila perlu. Konversi ulang: `python3 tools/convert_models.py <folder asli> modelengine/blueprints`.

## Collision

- Memakai blok `BARRIER` (tidak terlihat). Klik kanan pada barrier dianggap klik pada model.
- Hanya udara dan tanaman kecil yang diganti; data asli disimpan di `data.db` dan dipulihkan saat `/miner remove`. Blok padat tidak pernah ditimpa.
- Model diputar per 90° dan disejajarkan ke grid.
- Beberapa box: pakai `boxes:` (contoh smelter di `models.yml`). `/miner reload` menerapkan ulang ke objek yang chunk-nya sedang dimuat.
- **Selalu hapus objek dengan `/miner remove` sebelum uninstall**, supaya barrier tidak tertinggal.
- Entity hilang (misal `/kill`): default `mark`, barrier dilepas dan data ditandai.

## HUD BetterHud

Plugin mengatur logika; BetterHud hanya menggambar. Nilai dikirim lewat PlaceholderAPI (`%silverite_pointer%`, `%silverite_zone_start%`, `%silverite_time%`, `%silverite_phase%`, dll). Gambar dan layout dibuat oleh `tools/make_hud.py`. File yang sudah ada tidak ditimpa; hapus file `silverite` di `plugins/BetterHud` untuk memasang ulang.

## Tes di server

1. Spawn tiga objek, coba tembus dari semua sisi, restart, cek tidak ada model ganda.
2. Mining dengan pickaxe salah dan benar.
3. Kena, meleset, timeout, bergerak saat proses.
4. Tutup GUI, disconnect saat minigame, inventory penuh.
5. `/miner remove`: blok asli kembali.
