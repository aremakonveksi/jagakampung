package com.jagakampung.app.admin;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.jagakampung.app.R;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class DaftarLaporanActivity extends Activity {

    // Satu laporan (field sama dengan node "laporan" di Firebase)
    static class Laporan {
        String id, judul, kategori, status, deskripsi, alamat, pelapor;
        long dibuatPada;
    }

    // Semua laporan, dan laporan yang tampil setelah difilter
    private final List<Laporan> semua = new ArrayList<>();
    private final List<Laporan> tampil = new ArrayList<>();
    private final List<TextView> chips = new ArrayList<>();
    private String filterAktif = "semua";
    private LaporanAdapter adapter;

    private DatabaseReference laporanRef;
    private ValueEventListener listener;
    private boolean sudahMemuat = false;
    private String pesanError = null;

    private static final String[] KODE_FILTER = {"semua", "dilaporkan", "ditinjau", "diproses", "selesai", "ditolak"};
    private static final String[] LABEL_FILTER = {"Semua", "Dilaporkan", "Ditinjau", "Diproses", "Selesai", "Ditolak"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_daftar_laporan);
        com.jagakampung.app.EdgeToEdge.padRoot(this, true);

        laporanRef = FirebaseDatabase.getInstance().getReference("laporan");

        ListView list = findViewById(R.id.listLaporan);
        adapter = new LaporanAdapter();
        list.setAdapter(adapter);

        findViewById(R.id.tvKembali).setOnClickListener(v -> finish());

        buatFilter();
        terapkanFilter();

        // Ketuk kartu -> buka halaman detail (foto dimuat di sana)
        list.setOnItemClickListener((parent, view, position, id) -> {
            Laporan l = tampil.get(position);
            Intent i = new Intent(DaftarLaporanActivity.this, DetailLaporanActivity.class);
            i.putExtra("id", l.id);
            i.putExtra("judul", l.judul);
            i.putExtra("kategori", l.kategori);
            i.putExtra("status", l.status);
            i.putExtra("deskripsi", l.deskripsi);
            i.putExtra("alamat", l.alamat);
            i.putExtra("pelapor", l.pelapor);
            startActivity(i);
        });
    }

    // ===== MEMBACA DATA DARI FIREBASE =====

    @Override
    protected void onStart() {
        super.onStart();
        // Dipanggil lagi setiap data "laporan" berubah, jadi status yang baru
        // diubah di halaman detail langsung terlihat di sini.
        listener = new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                semua.clear();
                for (DataSnapshot anak : snapshot.getChildren()) {
                    Laporan l = new Laporan();
                    l.id = anak.getKey();
                    l.judul = teks(anak, "judul", "(tanpa judul)");
                    l.kategori = teks(anak, "kategori", "-");
                    l.status = teks(anak, "status", "dilaporkan");
                    l.deskripsi = teks(anak, "deskripsi", "-");
                    l.alamat = teks(anak, "alamatTeks", "-");
                    l.pelapor = teks(anak, "namaPelapor", "-");
                    Object waktu = anak.child("dibuatPada").getValue();
                    l.dibuatPada = (waktu instanceof Number) ? ((Number) waktu).longValue() : 0L;
                    semua.add(l);
                }
                // Antrean: dilaporkan dulu, lalu ditinjau/diproses, lalu selesai/ditolak.
                // Di dalam kelompok yang sama, yang terbaru di atas.
                Collections.sort(semua, (a, b) -> {
                    int pa = prioritas(a.status);
                    int pb = prioritas(b.status);
                    if (pa != pb) return Integer.compare(pa, pb);
                    return Long.compare(b.dibuatPada, a.dibuatPada);
                });
                sudahMemuat = true;
                pesanError = null;
                terapkanFilter();
            }

            @Override
            public void onCancelled(DatabaseError error) {
                pesanError = error.getMessage();
                terapkanFilter();
            }
        };
        laporanRef.addValueEventListener(listener);
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (listener != null) laporanRef.removeEventListener(listener);
    }

    private String teks(DataSnapshot induk, String kunci, String bawaan) {
        String nilai = induk.child(kunci).getValue(String.class);
        return (nilai == null || nilai.isEmpty()) ? bawaan : nilai;
    }

    // ===== FILTER STATUS =====

    private void buatFilter() {
        LinearLayout bar = findViewById(R.id.filterBar);
        for (int n = 0; n < KODE_FILTER.length; n++) {
            final String kode = KODE_FILTER[n];
            TextView chip = new TextView(this);
            chip.setTag(kode);
            chip.setTextSize(14);
            chip.setGravity(android.view.Gravity.CENTER);
            chip.setBackgroundResource(R.drawable.bg_chip);
            chip.setTextColor(getColorStateList(R.color.jk_chip_text));
            chip.setPadding(dp(14), dp(8), dp(14), dp(8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(dp(8));
            chip.setLayoutParams(lp);
            chip.setOnClickListener(v -> {
                filterAktif = kode;
                terapkanFilter();
            });
            bar.addView(chip);
            chips.add(chip);
        }
    }

    private void terapkanFilter() {
        tampil.clear();
        for (Laporan l : semua) {
            if (filterAktif.equals("semua") || l.status.equals(filterAktif)) {
                tampil.add(l);
            }
        }
        adapter.notifyDataSetChanged();

        // Teks keadaan: memuat / gagal / kosong
        TextView tvKosong = findViewById(R.id.tvKosong);
        if (pesanError != null) {
            tvKosong.setText("Gagal memuat: " + pesanError);
            tvKosong.setVisibility(View.VISIBLE);
        } else if (!sudahMemuat) {
            tvKosong.setText("Memuat laporan...");
            tvKosong.setVisibility(View.VISIBLE);
        } else if (tampil.isEmpty()) {
            tvKosong.setText(semua.isEmpty()
                    ? "Belum ada laporan masuk"
                    : "Tidak ada laporan dengan status ini");
            tvKosong.setVisibility(View.VISIBLE);
        } else {
            tvKosong.setVisibility(View.GONE);
        }
        gayaChips();
    }

    private int hitung(String kode) {
        if (kode.equals("semua")) return semua.size();
        int jumlah = 0;
        for (Laporan l : semua) if (l.status.equals(kode)) jumlah++;
        return jumlah;
    }

    private void gayaChips() {
        for (int n = 0; n < chips.size(); n++) {
            TextView chip = chips.get(n);
            String kode = KODE_FILTER[n];
            chip.setText(LABEL_FILTER[n] + " (" + hitung(kode) + ")");
            chip.setSelected(kode.equals(filterAktif));
        }
    }

    /** 0 = butuh tindakan, 1 = sedang ditangani, 2 = arsip. */
    private static int prioritas(String status) {
        switch (com.jagakampung.app.StatusUi.kunci(status)) {
            case com.jagakampung.app.StatusUi.DILAPORKAN: return 0;
            case com.jagakampung.app.StatusUi.DITINJAU:
            case com.jagakampung.app.StatusUi.DIPROSES: return 1;
            default: return 2;
        }
    }

    private static boolean selesaiAtauDitolak(String status) {
        String k = com.jagakampung.app.StatusUi.kunci(status);
        return com.jagakampung.app.StatusUi.SELESAI.equals(k)
                || com.jagakampung.app.StatusUi.DITOLAK.equals(k);
    }

    private int dp(int nilai) {
        return Math.round(nilai * getResources().getDisplayMetrics().density);
    }

    // Adapter: mengisi satu baris di daftar dengan satu laporan
    private class LaporanAdapter extends BaseAdapter {
        @Override public int getCount() { return tampil.size(); }
        @Override public Object getItem(int i) { return tampil.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            if (convertView == null) {
                convertView = LayoutInflater.from(DaftarLaporanActivity.this)
                        .inflate(R.layout.item_laporan, parent, false);
            }
            Laporan l = tampil.get(position);
            TextView tvJudul = convertView.findViewById(R.id.tvJudul);
            tvJudul.setText(l.judul);

            // Sudah selesai/ditolak = arsip: turunkan bobot visualnya
            boolean arsip = selesaiAtauDitolak(l.status);
            tvJudul.setTextColor(getColor(arsip
                    ? R.color.jk_text_secondary : R.color.jk_text));
            tvJudul.setTypeface(null, arsip
                    ? android.graphics.Typeface.NORMAL : android.graphics.Typeface.BOLD);

            ((TextView) convertView.findViewById(R.id.tvKategori))
                    .setText(com.jagakampung.app.warga.LaporanUtil.labelKategori(l.kategori)
                            + "  ·  " + l.pelapor);
            ((TextView) convertView.findViewById(R.id.tvWaktu))
                    .setText(com.jagakampung.app.warga.LaporanUtil.formatTanggal(l.dibuatPada));

            TextView tvStatus = convertView.findViewById(R.id.tvStatus);
            com.jagakampung.app.StatusUi.gayaiLabel(tvStatus, l.status, DaftarLaporanActivity.this);

            View bar = convertView.findViewById(R.id.vBar);
            bar.setBackgroundColor(getColor(arsip
                    ? R.color.jk_border
                    : com.jagakampung.app.StatusUi.warnaBar(l.status)));
            return convertView;
        }
    }
}
