package com.jagakampung.app.admin;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.jagakampung.app.BuildConfig;
import com.jagakampung.app.CekNotifWorker;
import com.jagakampung.app.LoginActivity;
import com.jagakampung.app.NotifUtil;
import com.jagakampung.app.NotifWatcher;
import com.jagakampung.app.R;
import com.jagakampung.app.StatusUi;
import com.jagakampung.app.UpdateDialog;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Dashboard admin. Semua angka dihitung langsung dari Firebase:
 * - kartu utama   : jumlah laporan berstatus "dilaporkan"
 * - baris kategori: jumlah laporan per kategori
 * - warga         : users dengan peran "warga"
 * - menunggu      : users dengan status "pending"
 *
 * Catatan: kategori disimpan huruf kecil oleh form warga (mis. "infrastruktur")
 * tetapi data lama bisa berkapital. Perbandingan dilakukan case-insensitive.
 */
public class DashboardActivity extends Activity {

    private static final int TEAL = Color.parseColor("#10766B");

    /** Kategori yang ditampilkan di dashboard (label tampilan). */
    private static final String[] KATEGORI = {"Infrastruktur", "Kebersihan", "Keamanan"};

    /** Jumlah per kategori, sudah digabung case-insensitive. */
    private final Map<String, Integer> jumlahKategori = new LinkedHashMap<>();

    private DatabaseReference root;
    private ValueEventListener pendengarLaporan;
    private ValueEventListener pendengarUsers;
    private NotifWatcher.Pasangan notifAdmin;

    /** True sejak tombol Keluar ditekan: error izin setelah signOut bukan masalah nyata. */
    private boolean sedangKeluar = false;

    private LinearLayout boxKategori;
    private TextView tvBelum, tvTotalLaporan, tvWarga, tvMenunggu;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dashboard);
        com.jagakampung.app.EdgeToEdge.padRoot(this, true);

        for (String k : KATEGORI) jumlahKategori.put(k.toLowerCase(Locale.ROOT), 0);

        tvBelum = findViewById(R.id.tvBelum);
        tvTotalLaporan = findViewById(R.id.tvTotalLaporan);
        tvWarga = findViewById(R.id.tvWarga);
        tvMenunggu = findViewById(R.id.tvMenunggu);
        boxKategori = findViewById(R.id.boxKategori);

        // Tampilan kartu/tombol diatur style XML (JkTombol/JkTombolOutline/bg_card).
        Button btnLaporan = findViewById(R.id.btnLaporan);
        btnLaporan.setOnClickListener(v ->
                startActivity(new Intent(this, DaftarLaporanActivity.class)));

        Button btnVerifikasi = findViewById(R.id.btnVerifikasi);
        btnVerifikasi.setOnClickListener(v ->
                startActivity(new Intent(this, VerifikasiAkunActivity.class)));

        Button btnCekAkun = findViewById(R.id.btnCekAkun);
        btnCekAkun.setOnClickListener(v ->
                startActivity(new Intent(this, CekAkunActivity.class)));

        // Keluar: teks tenang (bukan tombol merah)
        View btnKeluar = findViewById(R.id.btnKeluar);
        btnKeluar.setOnClickListener(v -> {
            // Lepas pendengar sebelum sesi dicabut, supaya Firebase tidak
            // melaporkan "permission denied" sebagai kegagalan memuat data.
            sedangKeluar = true;
            lepasPendengar();
            CekNotifWorker.hentikan(this);
            FirebaseAuth.getInstance().signOut();
            Intent masuk = new Intent(this, LoginActivity.class);
            masuk.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(masuk);
            finish();
        });

        root = FirebaseDatabase.getInstance().getReference();
        buatBarisKategori();
        pasangPendengar();

        // Versi + tombol update manual
        TextView tvVersi = findViewById(R.id.tvVersi);
        tvVersi.setText(getString(R.string.versi_terpasang, BuildConfig.VERSION_NAME));
        findViewById(R.id.btnUpdate).setOnClickListener(v -> UpdateDialog.cekManual(this));

        NotifUtil.siapkanKanal(this);
        NotifUtil.mintaIzin(this);

        // Notifikasi lokal: ada laporan baru masuk
        notifAdmin = NotifWatcher.pasangAdmin(this);

        // Pemeriksaan latar berkala
        CekNotifWorker.jadwalkan(this);

        // Cek update senyap sekali saat dashboard dibuka
        UpdateDialog.cekSenyap(this);
    }

    // ============================================================
    // Baca Firebase
    // ============================================================

    private void pasangPendengar() {
        pendengarLaporan = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                int total = 0;
                for (String k : jumlahKategori.keySet()) jumlahKategori.put(k, 0);

                // Hitung per status: dipakai untuk angka utama + batang tersegmentasi
                int[] perStatus = new int[StatusUi.SEMUA.length];
                for (DataSnapshot anak : snapshot.getChildren()) {
                    total++;
                    String status = StatusUi.kunci(teks(anak, "status", "dilaporkan"));
                    perStatus[indexStatus(status)]++;

                    String kat = teks(anak, "kategori", "").toLowerCase(Locale.ROOT);
                    if (jumlahKategori.containsKey(kat)) {
                        jumlahKategori.put(kat, jumlahKategori.get(kat) + 1);
                    }
                }

                int perluDitangani = perStatus[indexStatus(StatusUi.DILAPORKAN)];
                tvBelum.setText(String.valueOf(perluDitangani));
                findViewById(R.id.ivWarningBelum).setVisibility(
                        perluDitangani > 0 ? View.VISIBLE : View.GONE);
                // Nol tidak perlu berteriak merah
                tvBelum.setTextColor(getColor(perluDitangani > 0
                        ? R.color.jk_danger : R.color.jk_text_muted));
                tvTotalLaporan.setText("dari " + total + " laporan masuk");
                gambarBatangStatus(perStatus);
                perbaruiBarisKategori();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                if (sedangKeluar || isFinishing()) return;
                Toast.makeText(DashboardActivity.this,
                        "Gagal memuat laporan: " + error.getMessage(), Toast.LENGTH_LONG).show();
            }
        };
        root.child("laporan").addValueEventListener(pendengarLaporan);

        pendengarUsers = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                int warga = 0;
                int pending = 0;
                for (DataSnapshot anak : snapshot.getChildren()) {
                    if ("warga".equalsIgnoreCase(teks(anak, "peran", ""))) warga++;
                    if ("pending".equalsIgnoreCase(teks(anak, "status", ""))) pending++;
                }
                tvWarga.setText(String.valueOf(warga));
                tvMenunggu.setText(String.valueOf(pending));
                // Nol tidak boleh mencuri perhatian
                tvMenunggu.setTextColor(getColor(pending > 0
                        ? R.color.jk_primary : R.color.jk_text_muted));
                findViewById(R.id.ivWarningMenunggu).setVisibility(
                        pending > 0 ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                if (sedangKeluar || isFinishing()) return;
                Toast.makeText(DashboardActivity.this,
                        "Gagal memuat warga: " + error.getMessage(), Toast.LENGTH_LONG).show();
            }
        };
        root.child("users").addValueEventListener(pendengarUsers);
    }

    private static int indexStatus(String kunci) {
        for (int i = 0; i < StatusUi.SEMUA.length; i++) {
            if (StatusUi.SEMUA[i].equals(kunci)) return i;
        }
        return 0;
    }

    /** Batang proporsi status: lebar segmen mengikuti jumlah, warna dari token. */
    private void gambarBatangStatus(int[] perStatus) {
        LinearLayout bar = findViewById(R.id.barStatus);
        bar.removeAllViews();

        int total = 0;
        for (int n : perStatus) total += n;
        if (total == 0) {
            bar.setVisibility(View.GONE);
            findViewById(R.id.tvLegenda).setVisibility(View.GONE);
            return;
        }
        bar.setVisibility(View.VISIBLE);
        findViewById(R.id.tvLegenda).setVisibility(View.VISIBLE);

        for (int i = 0; i < perStatus.length; i++) {
            if (perStatus[i] == 0) continue;
            View segmen = new View(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.MATCH_PARENT, perStatus[i]);
            lp.setMarginEnd(i == perStatus.length - 1 ? 0 : dp(2));
            segmen.setLayoutParams(lp);
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(4));
            bg.setColor(getColor(StatusUi.warnaBar(StatusUi.SEMUA[i])));
            segmen.setBackground(bg);
            bar.addView(segmen);
        }

        StringBuilder legenda = new StringBuilder();
        for (int i = 0; i < perStatus.length; i++) {
            if (perStatus[i] == 0) continue;
            if (legenda.length() > 0) legenda.append("   ·   ");
            legenda.append(StatusUi.label(StatusUi.SEMUA[i]))
                    .append(' ').append(perStatus[i]);
        }
        ((TextView) findViewById(R.id.tvLegenda)).setText(legenda.toString());
    }

    private String teks(DataSnapshot anak, String kunci, String cadangan) {
        Object v = anak.child(kunci).getValue();
        return v == null ? cadangan : String.valueOf(v);
    }

    private void lepasPendengar() {
        if (root == null) return;
        if (pendengarLaporan != null) {
            root.child("laporan").removeEventListener(pendengarLaporan);
            pendengarLaporan = null;
        }
        if (pendengarUsers != null) {
            root.child("users").removeEventListener(pendengarUsers);
            pendengarUsers = null;
        }
    }

    @Override
    protected void onDestroy() {
        if (notifAdmin != null) notifAdmin.lepas();
        lepasPendengar();
        super.onDestroy();
    }

    // ============================================================
    // Baris kategori
    // ============================================================

    private void buatBarisKategori() {
        boxKategori.removeAllViews();
        int urutan = 0;
        for (String label : KATEGORI) {
            LinearLayout baris = new LinearLayout(this);
            baris.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams lpBaris = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (urutan > 0) lpBaris.topMargin = dp(16);
            baris.setLayoutParams(lpBaris);

            LinearLayout atas = new LinearLayout(this);
            atas.setOrientation(LinearLayout.HORIZONTAL);

            TextView nama = new TextView(this);
            nama.setText(label);
            nama.setTextSize(15);
            nama.setTextColor(getColor(R.color.jk_text));
            nama.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView angka = new TextView(this);
            angka.setText("0");
            angka.setTextSize(15);
            angka.setTextColor(getColor(R.color.jk_text));
            angka.setTypeface(null, android.graphics.Typeface.BOLD);

            atas.addView(nama);
            atas.addView(angka);

            LinearLayout jalur = new LinearLayout(this);
            LinearLayout.LayoutParams lpJalur = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(6));
            lpJalur.topMargin = dp(6);
            jalur.setLayoutParams(lpJalur);
            GradientDrawable bgJalur = new GradientDrawable();
            bgJalur.setCornerRadius(dp(3));
            bgJalur.setColor(getColor(R.color.jk_surface_alt));
            jalur.setBackground(bgJalur);

            View isi = new View(this);
            isi.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            GradientDrawable bgIsi = new GradientDrawable();
            bgIsi.setCornerRadius(dp(3));
            bgIsi.setColor(getColor(R.color.jk_primary));
            isi.setBackground(bgIsi);
            jalur.addView(isi);

            baris.addView(atas);
            baris.addView(jalur);
            boxKategori.addView(baris);

            // simpan referensi supaya bisa diperbarui
            baris.setTag(new View[]{angka, isi});
            urutan++;
        }
        perbaruiBarisKategori();
    }

    private void perbaruiBarisKategori() {
        if (boxKategori == null) return;

        int maks = 1;
        for (int v : jumlahKategori.values()) maks = Math.max(maks, v);

        for (int n = 0; n < boxKategori.getChildCount(); n++) {
            LinearLayout baris = (LinearLayout) boxKategori.getChildAt(n);
            Object tag = baris.getTag();
            if (!(tag instanceof View[])) continue;

            View[] ref = (View[]) tag;
            TextView angka = (TextView) ref[0];
            View isi = ref[1];

            String kunci = KATEGORI[n].toLowerCase(Locale.ROOT);
            int jumlah = jumlahKategori.containsKey(kunci) ? jumlahKategori.get(kunci) : 0;

            angka.setText(String.valueOf(jumlah));

            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) isi.getLayoutParams();
            lp.weight = Math.max(jumlah, 0.0001f);
            isi.setLayoutParams(lp);

            View jalur = (View) isi.getParent();
            if (jalur instanceof LinearLayout) {
                ((LinearLayout) jalur).setWeightSum(maks + 0.0001f);
            }
        }
    }

    private int dp(int nilai) {
        return Math.round(nilai * getResources().getDisplayMetrics().density);
    }
}
