# Issue drafts (Fadli files these after the trivial test issue has gone through the pipeline)

## 1. Ekspor dan impor favorit dan playlist (besar) — digantikan oleh #99

> Draf ini sudah digantikan oleh #99 (cadangan dan pulihkan di Pengaturan, bagian Data). Tidak perlu difile ulang.

Saya mau bisa menyimpan favorit dan playlist ke satu file di HP, dan memulihkannya dari file itu, supaya data tidak hilang kalau ada update yang salah atau app harus dipasang ulang. Cukup lokal, tanpa internet. Tombolnya boleh di pengaturan atau di tempat yang menurut PM paling pas.

Catatan untuk PM: ini pertahanan terakhir untuk data yang tidak bisa dibuat ulang (WORKFLOW.md, gate Room). Tidak boleh memakai jaringan. Format file harus punya nomor versi. Impor tidak boleh menimpa data tanpa konfirmasi.

## 2. Log crash lokal (besar)

Kalau app crash, simpan stack trace terakhir ke file lokal, lalu saat app dibuka lagi tampilkan layar kecil "App berhenti tiba-tiba" dengan tombol Salin, supaya saya bisa menempelkannya ke issue. Tanpa internet, tanpa library crash reporting.

Catatan untuk PM: session tidak punya perangkat, jadi ini satu-satunya cara mereka melihat crash nyata. Pakai uncaught exception handler biasa; jangan ubah alur playback.

## 3. Arsipkan ROADMAP.md (kecil)

docs/ROADMAP.md sekarang 122 KB dan dibaca di setiap run. Pindahkan semua slice yang sudah dicentang ke docs/ROADMAP-archive.md, sisakan slice yang belum selesai dan bagian "Autonomous changes", dan beri tautan ke arsip di bagian atas. Tidak ada perubahan kode.
