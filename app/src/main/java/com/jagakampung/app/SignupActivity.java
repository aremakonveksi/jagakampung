package com.jagakampung.app;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.Locale;

public class SignupActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private UsersRepository usersRepository;
    private TextInputEditText etNama;
    private EditText etEmail;
    private View boxEmail;
    private TextView tvErrorEmail;
    private TextInputEditText etRt;
    private TextInputEditText etRw;
    private TextInputEditText etSandi;
    private MaterialButton btnDaftar;
    private ProgressBar progress;

    private static final int MINTA_LOKASI = 41;
    private FusedLocationProviderClient lokasiClient;
    /** Lokasi pembuatan akun, dikirim ke admin di halaman Cek Akun Warga. */
    private String lokasiTeks = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_signup);
        EdgeToEdge.padRoot(this, true);

        auth = FirebaseAuth.getInstance();
        usersRepository = new UsersRepository();
        lokasiClient = LocationServices.getFusedLocationProviderClient(this);

        etNama = findViewById(R.id.et_nama);
        etEmail = findViewById(R.id.et_email);
        boxEmail = findViewById(R.id.box_email);
        tvErrorEmail = findViewById(R.id.tv_error_email);
        etRt = findViewById(R.id.et_rt);
        etRw = findViewById(R.id.et_rw);
        etSandi = findViewById(R.id.et_sandi);
        btnDaftar = findViewById(R.id.btn_daftar);
        progress = findViewById(R.id.progress);
        TextView tvKeMasuk = findViewById(R.id.tv_ke_masuk);

        etEmail.setOnFocusChangeListener((v, fokus) -> {
            if (fokus) {
                sembunyikanErrorEmail();
                boxEmail.setBackgroundResource(R.drawable.bg_input_fokus);
            } else {
                boxEmail.setBackgroundResource(R.drawable.bg_input);
            }
        });
        etEmail.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                if (s.toString().contains("@")) {
                    tampilkanErrorEmail(getString(R.string.nama_email_salah));
                } else {
                    sembunyikanErrorEmail();
                }
            }
        });

        btnDaftar.setOnClickListener(v -> cobaDaftar());
        tvKeMasuk.setOnClickListener(v -> {
            startActivity(new Intent(SignupActivity.this, LoginActivity.class));
            finish();
        });
    }

    private void cobaDaftar() {
        String nama = teks(etNama);
        String namaEmail = teks(etEmail);
        String rt = teks(etRt);
        String rw = teks(etRw);
        String sandi = teks(etSandi);

        if (nama.length() < 3) {
            etNama.setError(getString(R.string.nama_min_tiga));
            etNama.requestFocus();
            return;
        }
        if (namaEmail.isEmpty()) {
            tampilkanErrorEmail(getString(R.string.nama_email_min));
            etEmail.requestFocus();
            return;
        }
        if (!EmailJaga.namaValid(namaEmail)) {
            // Termasuk bila pengguna menulis "@" sendiri: aplikasi menolak, bukan menebak
            tampilkanErrorEmail(getString(R.string.nama_email_salah));
            etEmail.requestFocus();
            return;
        }
        String email = EmailJaga.lengkapi(namaEmail);
        if (TextUtils.isEmpty(rt)) {
            etRt.setError(getString(R.string.rt_wajib));
            etRt.requestFocus();
            return;
        }
        if (TextUtils.isEmpty(rw)) {
            etRw.setError(getString(R.string.rw_wajib));
            etRw.requestFocus();
            return;
        }
        if (sandi.length() < 6) {
            etSandi.setError(getString(R.string.sandi_min_enam));
            etSandi.requestFocus();
            return;
        }

        setSibuk(true);
        mintaIzinLokasi(email, sandi, nama, rt, rw);
    }

    // ===== Lokasi pembuatan akun =====

    private void mintaIzinLokasi(String email, String sandi, String nama, String rt, String rw) {
        boolean izin = ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        if (izin) {
            ambilLokasi(email, sandi, nama, rt, rw);
            return;
        }
        requestPermissions(new String[]{
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION}, MINTA_LOKASI);
        // Hasil izin ditangani di onRequestPermissionsResult
        daftarTertunda = new Object[]{email, sandi, nama, rt, rw};
    }

    private Object[] daftarTertunda;

    @Override
    public void onRequestPermissionsResult(int kode, String[] izin, int[] hasil) {
        super.onRequestPermissionsResult(kode, izin, hasil);
        if (kode != MINTA_LOKASI) return;
        Object[] d = daftarTertunda;
        daftarTertunda = null;
        if (d == null) return;
        boolean diberi = hasil.length > 0 && hasil[0] == PackageManager.PERMISSION_GRANTED;
        if (diberi) {
            ambilLokasi((String) d[0], (String) d[1], (String) d[2], (String) d[3], (String) d[4]);
        } else {
            lokasiTeks = "Tidak diizinkan";
            buatAkun((String) d[0], (String) d[1], (String) d[2], (String) d[3], (String) d[4]);
        }
    }

    private void ambilLokasi(String email, String sandi, String nama, String rt, String rw) {
        lokasiClient.getLastLocation().addOnCompleteListener(task -> {
            Location l = task.isSuccessful() ? task.getResult() : null;
            lokasiTeks = l == null ? "Tidak diketahui"
                    : String.format(Locale.ROOT, "%.5f, %.5f", l.getLatitude(), l.getLongitude());
            buatAkun(email, sandi, nama, rt, rw);
        });
    }

    private void buatAkun(String email, String sandi, String nama, String rt, String rw) {
        auth.createUserWithEmailAndPassword(email, sandi)
                .addOnCompleteListener(this, task -> {
                    if (!task.isSuccessful()) {
                        setSibuk(false);
                        String pesan = task.getException() == null
                                ? getString(R.string.gagal_daftar)
                                : task.getException().getMessage();
                        Toast.makeText(this, pesan, Toast.LENGTH_LONG).show();
                        return;
                    }
                    FirebaseUser user = auth.getCurrentUser();
                    if (user == null) {
                        setSibuk(false);
                        Toast.makeText(this, R.string.gagal_daftar, Toast.LENGTH_LONG).show();
                        return;
                    }
                    simpanProfil(user.getUid(), nama, email, rt, rw);
                });
    }

    private void simpanProfil(String uid, String nama, String email, String rt, String rw) {
        usersRepository.simpanProfilBaru(uid, nama, email, rt, rw, lokasiTeks, (berhasil, pesan) -> {
            setSibuk(false);
            if (!berhasil) {
                Toast.makeText(this, pesan, Toast.LENGTH_LONG).show();
                return;
            }
            Toast.makeText(this, R.string.daftar_berhasil, Toast.LENGTH_LONG).show();
            startActivity(new Intent(SignupActivity.this, HomeActivity.class));
            finish();
        });
    }

    private void tampilkanErrorEmail(String pesan) {
        tvErrorEmail.setText(pesan);
        tvErrorEmail.setVisibility(View.VISIBLE);
        boxEmail.setBackgroundResource(R.drawable.bg_input_error);
    }

    private void sembunyikanErrorEmail() {
        tvErrorEmail.setVisibility(View.GONE);
        boxEmail.setBackgroundResource(R.drawable.bg_input);
    }

    private String teks(EditText input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }

    private void setSibuk(boolean sibuk) {
        progress.setVisibility(sibuk ? View.VISIBLE : View.GONE);
        btnDaftar.setEnabled(!sibuk);
    }
}
