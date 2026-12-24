# ECG Mobile Edge

Aplikasi Android untuk menjalankan model TensorFlow Lite klasifikasi ECG tiga kelas (Normal, LBBB, RBBB) langsung di ponsel. Aplikasi ini dipakai pada penelitian skripsi untuk mengevaluasi ResNet18-1D, MobileNetV2-1D, LSTM, dan GRU di Samsung Galaxy A24.

Pembentukan kohort, preprocessing, pelatihan, dan konversi ke TFLite tidak ada di sini. Semua itu berada di repo laptop. Repo ini dimulai dari berkas `.tflite` yang sudah jadi.

Aplikasi ini alat penelitian, bukan alat diagnosis.

## Dua mode evaluasi

| | Batch | Stream |
|---|---|---|
| Sumber sinyal | Dataset berlabel dalam ZIP | Sensor dada Polar H10 lewat Bluetooth |
| Preprocessing di ponsel | Tidak ada. Sinyal sudah 100 Hz dan ternormalisasi | 130 Hz ke 100 Hz, µV ke mV, lalu normalisasi |
| Metrik klasifikasi | Accuracy, precision, recall, F1, AUROC, ECE | Tidak ada, karena sinyal sensor tidak berlabel |
| Metrik kinerja | Latensi, throughput, CPU, RAM (PSS) | Sama, ditambah kontinuitas sinyal |

## Alur kode

Semua path di bawah relatif terhadap `app/src/main/java/id/ac/ecg/mobileedge/`.

**Batch**

1. `data/EvaluationRepository.kt` menerima ZIP, lalu `data/Contracts.kt` memeriksa isi, bentuk tensor, urutan kelas, dan SHA-256.
2. `data/ResearchInputProfile.kt` memastikan model dan dataset memakai preprocessing yang sama, lalu memotong rekaman menjadi jendela 1.000 sampel. Bila panjangnya bukan kelipatan 1.000, jendela terakhir dirapatkan ke akhir rekaman.
3. `data/InferenceEngine.kt` membungkus interpreter TFLite. Lima puluh inferensi pemanasan dijalankan dahulu dan tidak ikut dihitung.
4. Probabilitas semua jendela dalam satu rekaman dirata-ratakan. Kelas dengan rata-rata tertinggi menjadi prediksi rekaman.
5. `data/ClassificationMetrics.kt` dan `RecordClassification` menghitung metrik akhir.

**Stream**

1. `stream/PolarConnectionManager.kt` menghubungkan sensor dan menerima sampel ECG 130 Hz.
2. `StreamBuffer` di `stream/StreamPreprocessor.kt` menyimpan 1.300 sampel terakhir (10 detik). Buffer dikosongkan bila timestamp terputus.
3. `StreamPreprocessor.transform` mengubah µV ke mV, melakukan resampling 10/13 menjadi 1.000 sampel, lalu normalisasi.
4. `stream/StreamEvaluator.kt` mengatur pemanasan, persiapan sinyal 20–30 detik, dan sesi aktif 300 detik dengan jadwal satu prediksi setiap 2 detik.

Tampilan berada di folder `ui/`. `ui/EvaluationViewModel.kt` menghubungkan layar dengan kedua evaluator. Pemetaan fungsi yang lebih rinci ada di [docs/IMPLEMENTATION_GUIDE.md](docs/IMPLEMENTATION_GUIDE.md), yang mencatat riwayat sejak versi awal sehingga nomor versi dan daftar model di dalamnya bisa berbeda dari kode terbaru. Rancangan tampilan ada di [docs/UI_V1_SPEC.md](docs/UI_V1_SPEC.md).

## Normalisasi

Rumusnya `(x − μ) / σ` dengan sinyal dalam mV. Nilainya dihitung dari data latih dan dibekukan. Nilai di aplikasi harus sama dengan yang dipakai saat melatih model.

| Konstanta di `StreamPreprocessor.kt` | μ (mV) | σ (mV) | Dipakai oleh |
|---|---|---|---|
| `SOURCE_MEAN`, `SOURCE_SD` | −0,0020394792962952933 | 0,17551862287584283 | Seluruh 20 model di folder `models/` |
| `MEAN`, `SD` | −0,002196804749403181 | 0,17181388771997128 | Model lama seed 42, disimpan untuk kompatibilitas |

Pasangan pertama dihitung dari 7.459 rekaman latih PTB-XL. Jangan mengganti angkanya tanpa melatih ulang model.

Pada mode Batch konstanta ini tidak dipakai, karena dataset sudah dinormalisasi di laptop.

## Model

Folder `models/` berisi 20 paket yang siap diimpor: empat arsitektur, masing-masing dengan lima seed (20261211–20261215).

| Arsitektur | Berkas |
|---|---|
| ResNet18-1D | `d23_phone1124_resnet_s20261211.zip` dan `d23_final1130_resnet_s*.zip` |
| MobileNetV2-1D α0,35 | `d23_phone1124_mobile_s20261211.zip` dan `d23_local1122_mobilenet_width035_s*.zip` |
| LSTM 2×256 dengan average dan max pooling | `d23_phone1124_lstm_concat_s20261211.zip` dan `d23_final1130_lstm_s*.zip` |
| GRU 2×208 | `d23_gru_gru_2x208_frame8_s20261211.zip` dan `d23_final1130_gru_s*.zip` |

Semua paket dapat dipakai pada Batch. Stream hanya menerima empat paket seed 20261211. [models/DAFTAR_MODEL.csv](models/DAFTAR_MODEL.csv) mencatat arsitektur, seed, dan SHA-256 setiap berkas `.tflite`.

## Dataset uji

Folder `datasets/` berisi dua dataset uji untuk mode Batch. Sinyalnya Lead I, 100 Hz, dan sudah dinormalisasi, jadi bukan sinyal mentah.

| Berkas | Asal | Normal | LBBB | RBBB | Rekaman |
|---|---|---|---|---|---|
| `d23_local1122_ptbxl.zip` | PTB-XL fold 10, uji internal | 670 | 54 | 54 | 778 |
| `d23_local1122_sph.zip` | SPH, uji eksternal | 13.793 | 83 | 699 | 14.575 |

Sumber data:

- PTB-XL: Wagner dkk. (2020), *PTB-XL, a large publicly available electrocardiography dataset*, [doi:10.1038/s41597-020-0495-6](https://doi.org/10.1038/s41597-020-0495-6).
- SPH: *A large-scale multi-label 12-lead electrocardiogram database with standardized diagnostic statements* (2022), [doi:10.1038/s41597-022-01403-5](https://doi.org/10.1038/s41597-022-01403-5).

## Format paket impor

Berkas harus berada langsung di akar ZIP, tanpa subfolder dan tanpa berkas tambahan.

- **Model:** `model.tflite` dan `model_metadata.json`. Lihat salah satu ZIP di `models/` sebagai contoh.
- **Dataset:** `samples.npy` (float32), `labels.csv`, dan `dataset_metadata.json`. Dataset dengan panjang rekaman bervariasi menambahkan `records.csv`. Semua model penelitian memerlukan bentuk ini.

`labels.csv` memakai header `record_id,label_index,label_name`. Nilai `pipeline_sha256` dan `statistics_sha256` pada metadata dataset harus sama dengan milik model.

## Build

Kebutuhan: JDK 21, Android SDK 36 dengan build-tools 36.0.0, dan internet pada build pertama.

Buka folder ini di Android Studio, atau jalankan dari PowerShell. Bila memakai PowerShell, atur dahulu `JAVA_HOME` dan `ANDROID_HOME`.

```powershell
.\gradlew.bat testDebugUnitTest assembleRelease
```

APK terbentuk di `app/build/outputs/apk/release/`. Build release ditandatangani dengan debug keystore di `~/.android/debug.keystore`, jadi APK dari komputer lain memiliki tanda tangan berbeda dan tidak bisa langsung memperbarui aplikasi yang sudah terpasang.

Untuk memperbarui aplikasi tanpa menghapus katalog dan riwayat:

```powershell
adb install -r app\build\outputs\apk\release\app-release.apk
```

## Pengujian

- `app/src/test` berisi uji unit yang berjalan di laptop.
- `app/src/androidTest` berisi uji yang berjalan di ponsel. Kodenya lengkap, tetapi paket data uji lama yang besar tidak disertakan, sehingga uji yang membaca `assets/record3` dan `assets/v2210` tidak dapat dijalankan dari repo ini.

**Jangan menjalankan `connectedAndroidTest` di ponsel yang menyimpan hasil penelitian.** Gradle mencopot aplikasi setelah uji selesai sehingga datanya hilang, dan beberapa kelas, seperti `V1HistoryMaintenanceTest`, memang dibuat untuk membersihkan riwayat.
