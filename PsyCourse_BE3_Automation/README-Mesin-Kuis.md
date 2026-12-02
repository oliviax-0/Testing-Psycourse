# Mesin Kuis: assertion UI dan API

Jalankan `Test Suites/Mesin_Kuis_Assertions` dengan profil Staging dan Chrome.
Gunakan aplikasi dan database pengujian yang terisolasi: tes membuat dan
menyelesaikan attempt yang tersimpan di riwayat. Isi `studentEmail` dan
protected `studentPassword` pada profil; QZ-14 juga memerlukan kredensial
akun berbeda pada `adminEmail` dan `adminPassword`. Jangan commit kredensial.

Test 1 memerlukan soal aktif; QZ-01 secara eksplisit mengharapkan lima soal.
Test 2 memerlukan soal aktif dan entitlement. QZ-06 dan QZ-07 menunggu sampai
timer server habis (misalnya 10 menit untuk durasi 600 detik). Tes tidak
mengubah waktu sistem maupun data konfigurasi aplikasi. QZ-03 menunggu tiga
menit untuk memeriksa tes tanpa timer.

QZ-08 dan QZ-11 memerlukan file JSON lokal tepercaya yang memetakan setiap ID soal
fixture ke indeks pilihan benar berbasis nol. Set environment variable
`PSYCOURSE_QZ_ANSWER_KEY_FILE` ke lokasi file itu sebelum membuka Katalon.
File dan isinya tidak boleh di-commit atau diperoleh dari API publik.

QZ-11 menjawab satu soal dengan benar dan membiarkan soal lainnya kosong.
Tes memeriksa skor dan peringatan eksplisit tentang soal yang belum dijawab.
Jumlah soal yang sudah dijawab saja tidak dianggap sebagai peringatan.

QZ-16 membuka kembali URL tes dengan ID attempt yang sudah selesai di
`sessionStorage` dan memeriksa pengalihan ke hasil attempt tersebut. Tes juga
mencoba mengganti jawaban yang tersimpan dengan pilihan lain; API harus menolak
dengan HTTP 409 `ATTEMPT_FINISHED` dan jawaban tetap sama. Soal pertama harus
memiliki setidaknya dua pilihan.

Uji manual QZ-08, QZ-11, dan QZ-13 dilaporkan sesuai expected result (PASS);
catatannya ada pada deskripsi/comment test case masing-masing. Ini adalah hasil
manual, bukan hasil eksekusi Katalon.

Otomasi QZ-13 masih ditandai BLOCKED karena guard saat ini menyatakan aplikasi
hanya menyimpan ID attempt di `sessionStorage`, sehingga otomasi belum menguji
pemulihan setelah browser ditutup. Katalon akan mencatat BLOCKED sebagai
kegagalan agar tidak terlihat seperti PASS. Sinkronkan guard otomasi dengan
hasil uji manual sebelum mengklaim QZ-13 lulus secara otomatis. Fixture yang
belum tersedia juga menghasilkan kegagalan yang menjelaskan prasyaratnya.
Kegagalan assertion lainnya menunjukkan hasil aktual tidak sesuai. Lihat Log
Viewer dan laporan suite untuk status tiap test case.

Source acuan: branch `develop` PsyCourse, commit
`b432223c5395cb9fbd2044650a64a1c4c2cee4cf`.

## Akses Test 2

Jalankan QZ-17, QZ-18, dan QZ-19 satu per satu dari Test Cases/Mesin_Kuis.
Sebelum tiap tes, gunakan `studentEmail` dan protected `studentPassword`
akun yang sesuai di profil Staging:

- QZ-17: akun Free tanpa entitlement Single Test atau Premium; Test 2 Logika
  terkunci di UI dan POST attempt harus ditolak dengan HTTP 403.
- QZ-18: akun Single Test aktif untuk `logika-test-2`, tanpa Premium; Logika
  terbuka tetapi Test 2 Numerik terkunci.
- QZ-19: akun Premium aktif; Test 2 Logika dan Numerik terbuka.

Test 2 Logika harus aktif dan memiliki soal aktif; Test 2 Numerik harus aktif
untuk memeriksa perbedaan akses. QZ-18 dan QZ-19 membuat attempt Logika baru.
Ketiga tes memeriksa entitlement yang sudah ada, bukan proses pembayaran:
tidak membuat transaksi, mengubah paket, atau menghapus data. Akun atau fixture
yang tidak sesuai ditandai BLOCKED. Log dan HAR dapat berisi cookie sesi;
jangan bagikan tanpa menyunting informasi sensitif.
