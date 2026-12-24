# mobile-V2210 — panduan implementasi sesi versi 8

## Identitas dan alur

Paket `id.ac.ecg.mobileedge`, label **ECG Mobile Edge**, versi `0.9-surface-spacing`
(versionCode 8). Sertifikat pembaruan tetap sama. Empat menu: Model, Dataset,
Evaluasi, Hasil. Model dan dataset diimpor sebagai ZIP tervalidasi.

Batch: pilihan mode → persiapan satu halaman → proses → simpan/buang → pilihan
mode. Stream: pilihan mode → model/config/kondisi/pairing → proses → simpan/buang.
Sesi tetap berjalan saat berpindah menu, tetapi berhenti tidak lengkap saat aplikasi
masuk latar belakang. Rotasi tidak menghentikan sesi. Tidak ada foreground service.
Hasil belum disimpan bertahan hanya selama proses aplikasi hidup.

## Pemetaan untuk Bab 5.2–5.3

Semua sumber di bawah relatif terhadap `app/src/main/java/id/ac/ecg/mobileedge/`.
Gunakan nama fungsi sebagai jangkar kutipan, kemudian jelaskan input, alur, output,
dan pengujiannya. Jangan menganggap potongan UI sebagai rumus metrik.

| Materi laporan | Lokasi dan fungsi inti | Input → output |
|---|---|---|
| Pengendalian sesi | data/EvaluationSessionController.kt: begin, stop, finish, saved, discard | tindakan → fase sesi |
| Penghubung UI | ui/EvaluationViewModel.kt: launchSession, start, startStream | konfigurasi → StateFlow UiState |
| Batch | data/BatchEvaluator.kt: evaluate | paket tervalidasi → JSON hasil |
| Inferensi | data/InferenceEngine.kt: TfliteSession.verifyShapeAndType/invoke | tensor → probabilitas dan timing |
| Metrik berjalan | data/EvaluationSessionController.kt: MetricsAccumulator.add | pasangan kelas → accuracy/macro F1 |
| Metrik final | data/ClassificationMetrics.kt: Metrics.classification/percentile | label/probabilitas → CM, P/R/F1/support |
| Sensor | stream/PolarConnectionManager.kt: search/connect/stream | SDK Polar → sampel ECG bertimestamp |
| Kontinuitas | stream/StreamPreprocessor.kt: StreamBuffer.add/snapshot | sampel → jendela kontinu terbatas |
| Preprocessing | stream/StreamPreprocessor.kt: transform | 1300 µV → 1000 nilai ternormalisasi |
| Stream | stream/StreamEvaluator.kt: evaluate | ECG + profil + konfigurasi → hasil tanpa ground truth |
| Penyimpanan | data/EvaluationRepository.kt: importPackage, save, discard, export | ZIP/hasil/URI → berkas tervalidasi |
| Layar | ui/SessionScreens.kt, EvaluateFragment.kt, StreamFragment.kt | state → persiapan/proses/riwayat/komparasi |
| Detail hasil | ui/ResultsFragment.kt | JSON lama/baru → klasifikasi atau Stream |
| Dialog | ui/BlurDialogBuilder.kt | snapshot layar → blur sekali per modal |

```mermaid
stateDiagram-v2
    Idle --> Preparing: mulai
    Preparing --> Running: persiapan selesai
    Running --> Completed: selesai
    Preparing --> Interrupted: berhenti
    Running --> Interrupted: berhenti / latar / sensor putus
    Preparing --> Failed: gagal
    Running --> Failed: gagal
    Completed --> Saved: simpan
    Interrupted --> Saved: simpan hasil parsial yang tersedia
    Completed --> Discarded: buang
    Interrupted --> Discarded: buang
    Failed --> Discarded: buang
    Saved --> Preparing: sesi berikutnya
    Discarded --> Preparing: sesi berikutnya
```

## Kontrak dan penyimpanan

Batch tetap membaca paket v1 serta v2 NPY + CSV label + metadata (v2 menambah
records.csv). Tidak ada preprocessing ulang pada Batch. Input v2 tidak dipotong
atau dipadding. Validasi tensor, kuantisasi, hash, kelas, reset state dan 50 warm-up
dipertahankan. Protokol UI baru `batch_session_ui_v4` membedakan overhead versi ini.

Hasil kerja berada dalam cache `pending_sessions/<UUID>/`, tidak muncul pada Hasil.
Simpan memindahkan direktori ke `files/runs/<UUID>/` dengan rename pada penyimpanan
internal yang sama; operasi gagal tetap mempertahankan hasil sementara. Buang hanya
menghapus direktori sementara yang dimiliki repository. Startup membersihkan cache
sesi, bukan katalog atau hasil tersimpan. Format JSON lama tetap dibaca; field baru
`mode`, `status`, `stop_reason`, durasi dan detail pengukuran bersifat tambahan.

Batch menyimpan `run_result.json` dan `predictions.csv`; waveform tetap merujuk
dataset dengan hash cocok. Stream juga menyimpan `raw_ecg.csv`, `events.jsonl`,
dan daftar prediksi jendela/timing dalam JSON. Tidak ada sinkronisasi cloud.

## Profil Stream

Hanya tiga model aktif seed42 yang hash artefak dan kontraknya cocok. Signal:
130Hz/µV → 10 detik kontinu → mV → resample_poly 10/13 Kaiser beta5 dengan zero
extension per jendela → 100Hz → normalisasi source-training → float32[1,1000,1].
Tidak memakai pipeline Polar lama 250Hz, Butterworth, z-score per jendela, atau
R-peak. Coefficient FIR dibekukan; fixture 20 jendela sintetis menyertakan impuls
tepi. Gate maksimum selisih input ternormalisasi 1e-5 terhadap SciPy.

Mean mV=-0.002196804749403181; SD populasi mV=0.17181388771997128.
Statistik tidak di-fit ulang. Identitas pipeline dan statistik diperiksa saat memilih
model. ECG dada H10 bukan Lead I source; output live hanya demonstrasi operasional,
tanpa klaim accuracy atau diagnosis.

Persiapan 50 warm-up dan gate bersiap 20–30 detik tanpa inferensi sensor, aktif 300 detik,
prediksi tiap 2 detik, satu interpreter. Gap >0,5ms dari periode sensor atau timestamp
mundur/non-finite mengosongkan ring buffer 1300 titik. Input konstan ditolak.
Arrival lebih tua dari 1,2 detik menolak slot; 6 detik tanpa data menghentikan sesi.
Tidak mengejar slot terlewat. Channel sensor dibatasi 64 frame; overflow menghentikan
sesi. Putus koneksi menghentikan sesi dan tidak melakukan resume otomatis.

## Pengukuran dan komparasi

CPU proses mentah: 100%=satu CPU logis; UI membagi dengan kapasitas CPU tersedia.
RAM=PSS MiB. Sampling sekitar 1 detik; bukan pengukuran puncak absolut. Waktu
persiapan terpisah dari durasi aktif. Wall inference meliputi encoding/reset/decode;
invoke-only dan native timing dicatat terpisah. Laju aktual=jumlah/durasi aktif;
throughput wall inferensi=jumlah/jumlah wall inference. Keduanya bukan angka yang
sama, terutama Stream dengan jadwal 0,5 jendela/detik.

Komparasi 2–3 hasil mengharuskan konfigurasi, perangkat/runtime, urutan kelas dan
protokol sama. Batch juga memerlukan hash dataset. Stream memerlukan profil,
sensor, kondisi sesi dan durasi target sama; sinyal antarsesi tetap berbeda. Sesi
tidak lengkap dan mode berbeda tidak dipasangkan. Tidak menetapkan pemenang global.

## Bukti verifikasi

Lihat TEST_REPORT.md dan laporan versi4. Pengujian fixture, perangkat Android, dan
sensor H10 fisik merupakan tiga cakupan yang berbeda. Bukti lama tetap historis;
tidak otomatis dianggap bukti kelulusan versi4.

## Penyempurnaan UI versi 5 — pemetaan tambahan

| Materi | Lokasi/fungsi | Fungsi dalam laporan |
|---|---|---|
| Sistem visual | ui/UiKit.kt: card, MetricTile, metricRows | Hierarki judul, kartu nilai, jarak dan warna |
| Konfigurasi bersama | ui/EvaluateFragment.kt: PreparationFragment; fragment_evaluate.xml | Satu layout untuk Batch/Stream, aturan sumber dan kesiapan |
| Koneksi sensor | ui/StreamFragment.kt: showPolarPairing; stream/PolarConnectionManager.kt: verifyEcgReady | Panel pairing, pemeriksaan ECG 130 Hz sebelum mulai |
| Penyimpanan nama | data/ResultNaming.kt: resolve/next; EvaluationRepository.save | Nama opsional H01 dst., ditulis atomik sebelum commit folder |
| Proses | ui/SessionScreens.kt: ProcessFragment | Metrik utama, status tahap, kontrol hasil, dialog nama |
| Grafik berlabel | ui/RecordWaveView.kt: WavePanel.show | Label aktual/prediksi per rekaman dan navigasi sebelumnya/berikutnya |
| Komparasi | ui/SessionScreens.kt: ComparisonFragment; ComparisonDialog.table/rejection | Pemilihan ringkas, 2–3 kolom tanpa geser horizontal, validasi identitas internal |
| Detail hasil | ui/ResultsFragment.kt: row/performanceGrid; fragment_results.xml | Tabel proporsional serta detail pengukuran yang dapat dibuka |
| Regresi | androidTest/.../RefinedUiTest.kt; test/.../ResultNamingTest.kt | Preservasi data pascapembersihan, pengujian nama, tampilan, dan referensi per ID |

`display_name` adalah field tambahan, bukan ID folder. Nama tidak memengaruhi hash model/dataset, probabilitas, metrik atau pasangan komparasi. Penyimpanan tidak menjalankan inferensi ulang. Default H01 dipilih dari nomor H terbesar yang sudah tersimpan; nama kustom tidak dipakai sebagai path. JSON lama dibaca tanpa migrasi destruktif.

Protokol `batch_session_ui_v5` / `stream_session_ui_v5` membedakan pengamatan dengan UI baru dari v4. Loop model, 50 warm-up, preprocessing Batch dan transformasi Stream tetap dipertahankan. Penanda label pada grafik berlaku untuk rekaman/jendela, bukan detak; tidak menyalin semantik beat-level dari ilustrasi referensi.


## Perubahan persiapan Stream v6 (27 Oktober 2026)

- `stream/StreamPreparationPolicy.kt`: batas 20/30 detik, jendela siap, kesegaran
  paket; enum enam kondisi dan instruksi. Fungsi murni `decide` untuk Bab 5.3.
- `stream/StreamEvaluator.kt`: model + 50 warm-up → buffer ECG kontinu → gate
  kesiapan → commit konteks 1300 sampel → pengamatan aktif. Batas timestamp tetap.
- `ui/StreamStandbyDialog.kt`: popup membaca countdown dari evaluator/ViewModel;
  tidak memiliki timer evaluasi sendiri. State tetap tersedia saat rotasi.
- `ui/SessionScreens.kt`: pembukaan popup dijadwalkan setelah navigasi selesai
  agar tidak melakukan transaksi Fragment bersamaan.
- `ui/StreamFragment.kt`: selector kondisi, panel sensor bergulir yang dibatasi
  tinggi layar, footer Selesai di luar area gulir.
- `ui/UiKit.kt`, `res/values/styles.xml`: pusat ukuran/warna/font tombol umum.

Kontrak hasil tambahan: `preparation_total_ms`, `standby_min_ms`, `standby_max_ms`,
`context_samples`, `context_file`, `context_excluded_from_active`,
`frame_freshness_ms`, `preparation_gaps`. `sample_count` pada Stream v6 adalah
sampel valid fase aktif; konteks awal tidak dihitung. `stabilization_ms=0`
karena stabilisasi lama telah diganti persiapan terpisah. `preparation_ms`
performa tetap waktu persiapan interpreter dan warm-up.

Potongan laporan yang disarankan: keputusan `decide`, transisi READY pada
`evaluate`, dan kolektor state dialog. Bedakan pengujian UI fixture, parity
preprocessing sintetis, dan uji operasional sensor fisik.


## Perapian kontrol v7

`BlurDialogBuilder.create` memberi padding pada buttonPanel, terpisah dari
padding teks tombol. `PreparationFragment.tintChip` menyusun ColorStateList
checked/default dan memberi ukuran yang sama untuk setiap kelompok kontrol.
`DeviceDetailsButton` adalah style khusus untuk tombol spesifikasi; tombol umum
lainnya tetap memakai ActionButton putih. `Mulai Evaluasi` memakai accent mode.
Perubahan ini hanya presentasi; protokol Batch v5 dan Stream v6 tetap berlaku.


## Permukaan dan hierarki v8

`Section`/`CardHeading` dan `UiKit.card` memberi judul20sp tebal; `Subheading`
16sp dipakai untuk label konfigurasi. `PreparationFragment.tintChip` memakai
TEXT_ALIGNMENT_CENTER, latar kartu untuk unchecked, bidang40dp serta minimum
sentuh48dp. Warna selected dan ukuran tiap kelompok tetap stabil. XML persiapan
bersama mengatur jarak8dp dan tombol pairing kuning. `BlurDialogBuilder`
menyamakan margin akhir aksi dengan tepi konten24dp. ScrollView Polar mengukur
WRAP_CONTENT dengan batas tinggi maksimum, bukan mengunci tinggi awalnya.


## v10 — pemuatan hasil sesuai kebutuhan (9 November 2026)

| Komponen | Fungsi inti | Input → output |
|---|---|---|
| data/ResultCatalog.kt | summaries, cached, writeCache | folder hasil → RunSummary + indeks AtomicFile kecil |
| data/ResultCatalog.kt | ResultProjection.header/comparison | JsonReader → field terpilih; array besar di-skip sebelum JSONObject dibuat |
| data/ResultCatalog.kt | detail | satu UUID → RunItem lengkap, pembacaan di Dispatchers.IO |
| data/EvaluationRepository.kt | runSummaries, savedRun, comparisonRuns | adapter penyimpanan, penamaan dan penyimpanan cache hasil baru |
| ui/RunSummaryAdapter.kt | onCreateViewHolder/onBindViewHolder | ringkasan → baris RecyclerView yang digunakan ulang |
| ui/EvaluationViewModel.kt | savedRuns, comparison, openSaved/releaseSavedDetail | pekerjaan IO, pembatalan/token permintaan, state detail |
| ui/SessionScreens.kt | HistoryFragment, ComparisonFragment | daftar header, seleksi UUID, tombol Bandingkan |
| ui/ResultsFragment.kt | overlay pemuatan, kolektor state | satu hasil terpilih → tampilan detail/galat |

```mermaid
flowchart TD
    A[Hasil atau pemilih Komparasi] --> B[Daftar RunSummary dari cache kecil]
    B --> C[RecyclerView: baris terlihat]
    B -. Cache hilang atau berubah .-> D[Streaming JSON: lewati array besar]
    D --> B
    C -->|Klik satu hasil| E[Satu RunItem lengkap pada IO thread]
    C -->|Pilih 2–3 dan Bandingkan| F[Proyeksi metrik dan identitas terpilih]
    E --> G[Detail dan grafik sesuai pilihan]
    F --> H[Validasi kompatibilitas lalu tabel]
```

Indeks cache bukan format hasil/ekspor baru. JSON/CSV/ZIP sumber dipertahankan.
Identitas cache memakai schema1, UUID, panjang berkas dan lastModified; hasil
tersimpan aplikasi bersifat tetap setelah save. IO proyek eksternal yang mengubah
isi tetapi sengaja mempertahankan kedua atribut tersebut tidak terdeteksi oleh
fingerprint ini; penghapusan cache membangun ulang dari sumber.

Potongan laporan Bab 5: fungsi `summaries` dan `ResultProjection.value` untuk
penyaringan data, `openSaved` untuk pemuatan detail/pembatalan, dan adapter untuk
pemisahan data ringkas dari tampilan. Tidak menyalin seluruh berkas sebagai satu
fungsi besar. Bukti pengujian tercatat di laporan v10.


## v11 — konfigurasi sesuai kemampuan evaluator

`data/BatchExecutionPolicy.kt` memusatkan threadChoices/rejection dengan input
profilE35, backend, thread dan batas perangkat. `UiState` menyajikan kebijakan itu;
`EvaluationViewModel.normalizeConfiguration` menerapkannya saat model/mode/katalog
berubah. `configure/start` menolak konfigurasi tidak valid sebelum sesi dibuat.
`PreparationFragment` memakai daftar yang sama untuk kontrol dan statusMulai.
`LabeledBatchEvaluator` memeriksa kebijakan kembali sebelum memuat interpreter.

Untuk laporan Bab5: jelaskan alur kemampuanprofil → pilihanUI → validasiViewModel
→ validasievaluator. Inferensi/window/normalisasi tidak diubah. Bukti regresi
tersimpan pada V11_BATCH_CONFIG_TEST_REPORT.md.
