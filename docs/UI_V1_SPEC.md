# ECG Mobile Edge V1 · Laguna

Desain B dipilih 13 Desember 2026. [Galeri aplikasi di Galaxy A24](LAGUNA.html) memperlihatkan implementasi pada perangkat. Rancangan awal A–C di bagian bawah disimpan sebagai riwayat. Bila ada perbedaan, keputusan Laguna di bagian ini yang berlaku.

## Pembaruan 14 Desember 2026 · Laguna B

- Tema dapat dipilih di aplikasi: tombol Tema pada layar Evaluasi (Ikuti sistem, Terang, Gelap). Preferensi disimpan terpisah dari katalog.
- Komparasi 2–4 hasil memakai satu tabel: kolom metrik dan 2–4 kolom nilai selebar sama. Nilai terbaik disorot dengan latar teal muda, bukan mahkota, sehingga 4 kolom tidak bertumpuk.
- ResNet pada SPH dan CPSC2018 (protokol d23_batch_session_ui_v1) kini dapat dibandingkan dengan arsitektur lain (d23_thread_profile_v1). Keduanya mengukur waktu per rekaman. Tabel menampilkan peringatan dan tidak menyorot pemenang untuk baris waktu dan sumber daya. Klasifikasi dan ukuran model tetap disorot. Pemeriksa terkunci di data/ tidak diubah; penyamaan dilakukan di ComparisonDialog.
- Grafik proses Batch menampilkan cuplikan 5 detik untuk rekaman panjang (CPSC2018, SPH). Cubit untuk melihat seluruh rekaman.
- Status bar ikut teal pada layar Evaluasi dan Proses, tombol tanpa bayangan, daftar prediksi memakai kartu.
- Bukti layar: [verification/LagunaB](../verification/LagunaB). APK: dist/ECG-Mobile-Edge-V1-LagunaB-20261214.apk.
## Tampilan yang dipakai

Tema mengikuti preferensi terang atau gelap Android. Latar dan kartu terang memakai #EAF2F3 dan #FFFFFF dengan tombol #075D5E. Tema gelap memakai #0B191E dan #142B32 dengan tombol #87E0CE. Bidang grafik berwarna teal tua dengan garis mint. Gunakan sans sistem, judul 22 sp, judul bagian 16 sp, isi 14 sp, metrik 20 sp, angka tabular, dan tombol berbentuk kapsul. Jarak tepi 16 dp. Ikon aplikasi memakai gelombang mint pada bidang teal. Katalog dan hasil menggunakan nama arsitektur yang dapat dibaca. Identitas mentah pada hasil dapat diperiksa dengan membuka Detail teknis.

## Komparasi di tab Hasil

1. Buka **Bandingkan hasil**. Ketik pencarian seperti `PTB 20261211`, `SPH GRU` atau `Stream` untuk mempersempit daftar. Semua kata dicocokkan terhadap ringkasan dalam memori. Pilihan pengguna tetap ada saat pencarian berubah.
2. Pilih 2–4 hasil selesai. Untuk empat pilihan, UI membaca dua pasang hasil secara berurutan. Jika satu pembacaan gagal, seluruh perbandingan gagal. Layar selalu memeriksa gabungan hasil dengan satu acuan yang sama.
3. Untuk Batch, SHA-256 dataset dan urutan kelas harus sama. Nama singkat yang sama tidak membuktikan kohortnya sama. Kelima ID dataset disimpan supaya grafik lama tersedia. Katalog dan pemilih mengelompokkan lima ID tersebut menjadi tiga pilihan berdasarkan hash.
4. Untuk Stream, sumber Polar H10, sensor, profil, kondisi, durasi, jendela dan langkah harus sama. Komparasi menunjukkan kontinuitas dan performa. Rekaman tiap sesi berbeda. Tidak ada peringkat klasifikasi dari data sensor tanpa label.
5. Seluruh pilihan harus memakai satu mode. Jika arsitektur berbeda, semua seed harus sama. Jika satu arsitektur, seed boleh berbeda. Contoh yang diterima adalah empat arsitektur pada PTB-XL seed 20261211 atau GRU pada empat seed. Dua pasangan valid yang berbeda seed dan arsitektur tetap ditolak ketika digabung.
6. Syarat aplikasi asal terkait thread, backend, protokol, perangkat dan runtime tetap diperiksa. Sepuluh hasil ResNet pada SPH dan CPSC2018 memakai protokol pengukuran berbeda dari tiga arsitektur lain. Perbandingan lintas protokol ditolak dengan pesan asli. Untuk melihat empat model bersama, gunakan PTB-XL atau Stream yang cocok.
7. Mahkota emas berada di sebelah nilai terbaik setiap baris. Arah naik berlaku untuk Accuracy, Macro-F1, Macro Precision, Macro Recall, Throughput dan slot selesai. Arah turun berlaku untuk slot terlewat, median, p95, CPU, PSS, Peak PSS dan ukuran model. Peringkat mengikuti nilai asli sebelum pembulatan. Nilai seri mendapat mahkota bersama. Apabila satu nilai hilang atau tidak valid, baris itu tidak diberi mahkota. Tidak ada skor pemenang keseluruhan.

## Batas pengujian

Lihat [laporan pengujian](../V1_TEST_REPORT.md) untuk memisahkan pengujian perangkat, hasil arsip serta langkah yang belum diperiksa. Rancangan yang menyebut batas 2–3 hasil dan palet lama di bawah adalah arsip sebelum persetujuan pengguna.

---


## Arsip pilihan visual · 13 Desember 2026

[Buka perbandingan tiga desain dalam dua tema](UI_V1_3_DESAIN.html). Pilih satu nama untuk menyandingkan tema gelap dan terang desain itu. Pilih Semua desain untuk membandingkan susunan layar pada data yang sama. Pilihan ini berlaku di pratinjau lokal. Pemilik memilih Laguna.

| Konsep | Terang · latar / kartu / aksen | Gelap · latar / kartu / aksen | Susunan dan ukuran acuan |
|---|---|---|---|
| A · Grafit | #F2F3F2 / #FFFFFF / #097558 | #101112 / #2B2C2E / #62DEC0 | Tepi 16, sudut kartu 18, ikon 44 di dalam baris pilihan. Panel bawah untuk mode dan komparasi. Angka 19 dalam dua kolom pada bidang terpisah. Tombol utama hitam atau putih. |
| B · Laguna | #EAF2F3 / #FFFFFF / #006761 | #0B191E / #142B32 / #7CDEC9 | Tepi 17, sudut kartu 22. Bidang ECG selebar layar dengan garis #88F1D7, angka progres 34, ringkasan menumpang tepi bawah bidang grafik. Tombol berbentuk kapsul. |
| C · Iris | #F7F6FC / #FFFFFF / #6241B2 | #171523 / #242134 / #C7B3FF | Tepi 18, sudut kartu 12. Grafik berkisi lebih rapat. Dua angka 24 di atas ungu muda dan persik menonjolkan Accuracy dan Macro-F1 untuk Batch atau prediksi terakhir dan Confidence untuk Stream. |

Acuan visual berasal dari skripsi Muhammad Nadhil Luthfirrahman, Gambar 5.7–5.9 pada hlm. 87–89 dan 5.13–5.15 pada hlm. 110–112. Grafit mengadaptasi pemilihan melalui panel bawah, garis tipis antarmetrik, kontras tombol, serta sorotan nilai per baris. Unit klasifikasi Batch tetap rekaman. ECG ditampilkan sebagai cuplikan lima detik tanpa penanda detak. Warna gelap dan terang adalah interpretasi desain untuk ECG Mobile Edge.

**Lembar perbandingan** · [Mode](varian/all-mode.png) · [Persiapan](varian/all-setup.png) · [Batch](varian/all-batch.png) · [Stream](varian/all-stream.png) · [Hasil](varian/all-result.png) · [Komparasi](varian/all-compare.png)

Data berasal dari arsip HASIL_EVALUASI_HP_BATCH_STREAM. Batch menggambarkan progres pada 405 dari 778 rekaman PTB-XL. Detail hasil memakai seluruh 778 rekaman. Komparasi memakai MobileNetV2 dan GRU dengan seed 20261211 pada CPU 4 thread. Stream memakai sesi Polar H10 slot eksperimen 04 yang selesai dengan 125 dari 150 slot inferensi. Angka pada grafik berskala relatif. Tampilan ini menyimulasikan pembacaan hasil arsip. Tidak ada koneksi sensor atau inferensi baru.

Pemeriksaan pratinjau di Chrome mencakup lebar 360, 384, dan 390 piksel, dua ukuran teks simulasi serta buka-tutup Confusion Matrix. Konten dapat bergulir saat teks besar atau bagian tambahan dibuka. Implementasi Android tetap perlu diperiksa di perangkat. Kode pembuat pratinjau beserta lisensi Inter dan Manrope tersedia di direktori varian.

## Bahasa visual rancangan awal

| Peran | Aturan |
|---|---|
| Permukaan | Latar #F7F8FA, kartu putih #FFFFFF, pemisah #E3E6EB. Radius 12, tanpa elevasi atau bingkai kartu. |
| Aksi | Biru #1F4E79 untuk tombol utama, sorotan aktif dan ECG. Pilihan aktif #E4EFF9, label Batch #3B5B7A, Stream #4F6B3A dengan latar #EBF2E5. |
| Teks | #1B1F24 utama, #5B6472 sekunder. Roboto sistem. Judul 22 medium, bagian 16 medium, isi 14, keterangan 12, metrik 20 medium tabular. Satuan terpisah atau lebih kecil. |
| Status | #2E7D32 siap, #8A5300 peringatan dan #C62828 galat, selalu disertai teks. Aksi buang memakai teks merah tanpa isian merah. |
| Jarak | Tepi 16, antarkartu 12, isi kartu 16, label ke kontrol 8. Tombol 14 medium, radius 10, area sentuh minimal 48. Kontrol boleh membungkus jika lebar kurang. |
| Navigasi | Model, Dataset, Evaluasi, Hasil. Empat ikon berbeda dengan penanda biru lembut pada tab aktif. Tombol utama di atas navigasi, konten bergulir terpisah dan memperhitungkan inset sistem. |

## Tema gelap

[Pratinjau dua tema](preview.html) menyediakan tombol Terang dan Gelap di luar layar aplikasi agar kedua palet mudah dibandingkan. Pilihan awal pada pratinjau adalah Gelap. Pilihan tema Android belum ditetapkan. Tidak ada perubahan langkah evaluasi.

| Peran | Warna gelap |
|---|---|
| Latar, kartu, pemisah | #11161D, #1C232D, #323D4B |
| Teks utama dan keterangan | #EFF3F8 dan #B3BECC |
| Aksi utama dan teks tombol | #96C7F5 dan #0B2944 |
| Pilihan aktif dan garis input | #233D56 dan #66788E |
| Tag Batch dan Stream | #B3D4F4 di atas #233D56, #B4D39E di atas #2C3D30 |
| Siap dievaluasi | #90D5A8 disertai tanda centang dan teks |

## Istilah teknis

Gunakan bahasa Indonesia untuk instruksi, tindakan, judul bagian umum dan penjelasan. Pertahankan istilah teknis asli secara konsisten pada proses, riwayat, detail dan komparasi, termasuk teks aksesibilitas. Jangan mengubah kunci data atau hasil tersimpan.

| Konteks | Label |
|---|---|
| Ringkasan klasifikasi | Accuracy, Macro Precision, Macro Recall, Macro-F1 |
| Hasil per kelas | Precision, Recall, F1, Support |
| Perbandingan kelas | Confusion Matrix. Baris berisi kelas aktual dan kolom berisi prediksi. Sorot diagonal yang benar tanpa menyembunyikan jumlah kesalahan. |
| Inferensi dan pengukuran | Latency, Median, p95, Throughput, CPU, PSS, Peak PSS, Confidence. Sertakan satuan menurut data dan bedakan waktu per jendela dari per rekaman. |
| Konfigurasi | Batch, Stream, Dataset, Backend, Thread CPU, Seed, FP32, TFLite, NNAPI |
| Kontrol umum | Mulai evaluasi, Hentikan, Simpan hasil, Buang hasil, Detail teknis, Ekspor, Bandingkan hasil |

## Sketsa setiap layar

1. **Evaluasi** — judul / arahan singkat / kartu Batch dengan ikon rekaman dan chevron / kartu Stream dengan ikon gelombang dan chevron / navigasi. Seluruh permukaan tiap pilihan dapat ditekan. Ketika ada sesi belum diselesaikan, kembali ke proses sesuai pengendali lama.
2. **Mode Batch** — judul / perangkat dan detail / pemilih model dengan seed / pemilih dataset dengan jumlah dan kelas / status / backend dan thread CPU / tombol tetap Mulai evaluasi. Kontrol CPU mengikuti kebijakan lama. Alasan ketidakcocokan dipertahankan.
3. **Mode Stream (Polar H10)** — perangkat / model / sensor dan kondisi / Tentang sesi Stream / konfigurasi / Mulai evaluasi. Panel sensor bergulir dengan kondisi, izin, pemindaian, pilihan, koneksi dan pemeriksaan. Footer penutup tetap terlihat. Informasi sesi memuat persiapan 20–30 s, aktif 300 s, 10 s tiap 2 s, ECG 130 ke 100 Hz. ECG dada berbeda dari sadapan I. Tanpa label acuan tidak tersedia Accuracy atau F1. Confidence tidak menyatakan diagnosis.
4. **Persiapan Stream** — dialog instruksi sesuai posisi / hitung mundur / status kesiapan / Batalkan sesi. Satu sumber waktu tetap berasal dari evaluator.
5. **Proses** — identitas / progres dan n dari total / ECG serta aktual dan prediksi / grid nilai / CPU dan PSS / Hentikan. Stream menampilkan koneksi, kondisi, tahap, slot selesai dan terlewat, kelas, Confidence dan HR bila tersedia. Setelah selesai, Simpan hasil menjadi aksi utama dan Buang hasil berupa teks. Nama opsional tetap mengikuti Hxx.
6. **Model dan Dataset** — judul dan jumlah / pencarian / daftar berisi arsitektur, seed, format bobot, kelas, ukuran atau nama kohort dan jumlah / ikon hapus dengan konfirmasi / Unggah. Tidak mengubah berkas pada waktu menampilkan.
7. **Hasil** — judul dan jumlah / filter Semua, Batch, Stream dari ringkasan dalam memori / daftar judul, tag, sumber, tanggal dan Accuracy jika ada / Bandingkan hasil. Membuka satu baris hanya memuat satu hasil.
8. **Detail** — judul dan sumber / Klasifikasi, Performa, Prediksi / angka, tabel atau pencarian dan grafik menurut pilihan / Detail teknis tertutup / Ekspor. Stream memakai ringkasan sesi dan jendela. Ekspor memakai pemilih berkas lama untuk JSON diikuti CSV atau ZIP. Akses komparasi dipertahankan.
9. **Komparasi** — daftar hasil dengan pilihan 2–3 / Bandingkan / tabel per hasil dengan nilai terbaik tebal untuk metrik yang memiliki arah jelas. Jika tidak cocok, tampilkan alasan asli. Tidak menyimpulkan pemenang bagi semua metrik.

## Pemisahan teks dari data

| Selalu terlihat | Hanya di Detail teknis atau ekspor | Tidak ditampilkan sebagai nama |
|---|---|---|
| Model, seed, dataset, kelas, jumlah, ukuran dan status; waktu dan metrik relevan | UUID, profil, protokol, SHA-256, runtime dan waktu mulai/selesai bila tersedia | Nomor versi aplikasi, nama demo, kode internal, asal paket, path, sufiks historis, label uji dan ID mentah |
| Alasan penolakan asli, nama aman atau judul hasil dari metadata | Data mentah tetap apa adanya | Pengenal yang tak dikenali diberi nama netral |

## Pemeriksaan

Bandingkan pada ukuran teks 100% dan 130%, layar sempit serta rotasi. Pastikan konten dapat digulir sampai akhir, sasaran sentuh tetap, dialog bisa ditutup, aksi tidak tertutup bilah sistem, dan angka beserta satuan tidak terpotong. Uji grafis ini terpisah dari uji paritas model. Nilai di contoh detail mengikuti MobileNet seed 20261211 pada PTB-XL dari COMPLETE.json.

- Pemilihan model di Mode Batch/Stream kini dua langkah: arsitektur (ResNet18, MobileNetV2, LSTM, GRU), lalu seed beserta detail paket (format, kelas, ukuran). Model yang tidak didukung Stream diberi keterangan. Tetap memanggil chooseModel yang sama.
- Detail hasil: confusion matrix memakai sel sama lebar dengan angka di tengah; Detail teknis hanya tampil di tab Performa; pesan ekspor tidak lagi terbawa ke hasil lain.
- NNAPI dapat dipilih di Batch dan Stream, tetapi sesi tetap CPU: muncul info akselerator tidak tersedia, tombol Mulai abu-abu, dan ketukan membuka dialog Beralih ke CPU. Status sensor menampilkan 'Polar H10 siap' setelah terhubung.
