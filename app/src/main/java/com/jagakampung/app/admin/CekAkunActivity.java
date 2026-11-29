package com.jagakampung.app.admin;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.jagakampung.app.R;
import com.jagakampung.app.warga.LaporanUtil;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Cek akun warga: daftar lengkap (identitas, waktu & lokasi pendaftaran),
 * plus aksi nonaktifkan / aktifkan / hapus permanen. Setiap aksi dikonfirmasi.
 */
public class CekAkunActivity extends Activity {

    private static class Akun {
        String uid, nama, email, rt, rw, status, lokasi;
        Boolean aktif;
        long dibuatPada;
    }

    private final List<Akun> semua = new ArrayList<>();
    private AkunAdapter adapter;
    private DatabaseReference usersRef;
    private ValueEventListener listener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cek_akun);
        com.jagakampung.app.EdgeToEdge.padRoot(this, true);

        usersRef = FirebaseDatabase.getInstance().getReference("users");
        ListView list = findViewById(R.id.listAkun);
        adapter = new AkunAdapter();
        list.setAdapter(adapter);

        findViewById(R.id.tvKembali).setOnClickListener(v -> finish());
        ((TextView) findViewById(R.id.tvJumlah)).setText("Memuat akun...");
    }

    @Override
    protected void onStart() {
        super.onStart();
        listener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                semua.clear();
                for (DataSnapshot anak : snapshot.getChildren()) {
                    String peran = anak.child("peran").getValue(String.class);
                    if (!"warga".equalsIgnoreCase(peran)) continue;

                    Akun a = new Akun();
                    a.uid = anak.getKey();
                    a.nama = teks(anak, "nama", "-");
                    a.email = teks(anak, "email", "-");
                    a.rt = teks(anak, "rt", "-");
                    a.rw = teks(anak, "rw", "-");
                    a.status = teks(anak, "status", "pending");
                    a.lokasi = teks(anak, "lokasi", "");
                    Object aktif = anak.child("aktif").getValue();
                    a.aktif = (aktif instanceof Boolean) ? (Boolean) aktif : Boolean.TRUE;
                    Object waktu = anak.child("dibuatPada").getValue();
                    a.dibuatPada = (waktu instanceof Number) ? ((Number) waktu).longValue() : 0L;
                    semua.add(a);
                }
                Collections.sort(semua, (x, y) -> Long.compare(y.dibuatPada, x.dibuatPada));
                ((TextView) findViewById(R.id.tvJumlah)).setText(
                        semua.isEmpty() ? "Belum ada akun warga"
                                : semua.size() + " akun warga terdaftar");
                adapter.notifyDataSetChanged();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                ((TextView) findViewById(R.id.tvJumlah))
                        .setText("Gagal memuat: " + error.getMessage());
            }
        };
        usersRef.addValueEventListener(listener);
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (listener != null) usersRef.removeEventListener(listener);
    }

    private String teks(DataSnapshot induk, String kunci, String cadangan) {
        String nilai = induk.child(kunci).getValue(String.class);
        return (nilai == null || nilai.isEmpty()) ? cadangan : nilai;
    }

    // ===== Aksi admin =====

    private void ubahAktif(Akun a, boolean aktifBaru) {
        String judul = aktifBaru ? "Aktifkan akun?" : "Nonaktifkan akun?";
        String pesan = aktifBaru
                ? "Akun " + a.nama + " akan bisa masuk dan mengirim laporan lagi."
                : "Akun " + a.nama + " tidak akan bisa mengirim laporan sampai diaktifkan kembali.";
        new AlertDialog.Builder(this)
                .setTitle(judul)
                .setMessage(pesan)
                .setNegativeButton("Batal", null)
                .setPositiveButton(aktifBaru ? "Aktifkan" : "Nonaktifkan", (d, w) ->
                        usersRef.child(a.uid).child("aktif").setValue(aktifBaru)
                                .addOnCompleteListener(task -> {
                                    if (task.isSuccessful()) {
                                        Toast.makeText(this, "Akun " + a.nama
                                                + (aktifBaru ? " diaktifkan" : " dinonaktifkan"),
                                                Toast.LENGTH_SHORT).show();
                                    } else {
                                        Toast.makeText(this, "Gagal: " + pesanGagal(task.getException()),
                                                Toast.LENGTH_LONG).show();
                                    }
                                }))
                .show();
    }

    private void hapusAkun(Akun a) {
        new AlertDialog.Builder(this)
                .setTitle("Hapus permanen " + a.nama + "?")
                .setMessage("Data akun ini akan dihapus dari database dan tidak bisa dikembalikan. "
                        + "Laporan yang pernah dikirim tetap tersimpan.")
                .setNegativeButton("Batal", null)
                .setPositiveButton("Hapus", (d, w) ->
                        usersRef.child(a.uid).removeValue()
                                .addOnCompleteListener(task -> {
                                    if (task.isSuccessful()) {
                                        Toast.makeText(this, "Akun " + a.nama + " dihapus",
                                                Toast.LENGTH_SHORT).show();
                                    } else {
                                        Toast.makeText(this, "Gagal: " + pesanGagal(task.getException()),
                                                Toast.LENGTH_LONG).show();
                                    }
                                }))
                .show();
    }

    private String pesanGagal(Exception e) {
        return e == null ? "tidak diketahui" : e.getMessage();
    }

    // ===== Adapter =====

    private class AkunAdapter extends BaseAdapter {
        @Override public int getCount() { return semua.size(); }
        @Override public Object getItem(int i) { return semua.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            if (convertView == null) {
                convertView = LayoutInflater.from(CekAkunActivity.this)
                        .inflate(R.layout.item_akun_warga, parent, false);
            }
            final Akun a = semua.get(position);

            ((TextView) convertView.findViewById(R.id.tvNama)).setText(a.nama);
            ((TextView) convertView.findViewById(R.id.tvEmail)).setText(a.email);
            ((TextView) convertView.findViewById(R.id.tvRtRw)).setText("RT " + a.rt + " / RW " + a.rw);
            ((TextView) convertView.findViewById(R.id.tvDibuat))
                    .setText("Dibuat " + LaporanUtil.formatTanggal(a.dibuatPada));
            ((TextView) convertView.findViewById(R.id.tvLokasi))
                    .setText(a.lokasi.isEmpty()
                            ? "Lokasi pendaftaran: tidak tercatat"
                            : "Lokasi pendaftaran: " + a.lokasi);

            TextView tvStatus = convertView.findViewById(R.id.tvStatusAkun);
            com.jagakampung.app.StatusUi.gayaiLabel(tvStatus,
                    "approved".equals(a.status) ? "selesai"
                            : "rejected".equals(a.status) ? "ditolak" : "ditinjau",
                    CekAkunActivity.this);
            tvStatus.setText("approved".equals(a.status) ? "Disetujui"
                    : "rejected".equals(a.status) ? "Ditolak" : "Menunggu");

            boolean aktif = a.aktif == null || a.aktif;
            TextView tvKondisi = convertView.findViewById(R.id.tvKondisi);
            tvKondisi.setText(aktif ? "Status: aktif" : "Status: dinonaktifkan admin");
            tvKondisi.setTextColor(getColor(aktif
                    ? R.color.jk_text_secondary : R.color.jk_danger));

            com.google.android.material.button.MaterialButton btnAktif =
                    convertView.findViewById(R.id.btnAktif);
            btnAktif.setText(aktif ? "Nonaktifkan" : "Aktifkan");
            btnAktif.setOnClickListener(v -> ubahAktif(a, !aktif));

            com.google.android.material.button.MaterialButton btnHapus =
                    convertView.findViewById(R.id.btnHapus);
            btnHapus.setOnClickListener(v -> hapusAkun(a));

            return convertView;
        }
    }
}
