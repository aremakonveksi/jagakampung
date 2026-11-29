package com.jagakampung.app.warga;

import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Fungsi bantu: badge status, label kategori & format tanggal. */
public class LaporanUtil {

    /** Warna & label status diambil dari StatusUi (satu sumber token). */
    public static void terapkanStatus(TextView badge, String status) {
        com.jagakampung.app.StatusUi.gayaiLabel(badge, status, badge.getContext());
    }

    /** Kategori di database huruf kecil ("sosial") -> tampil "Sosial". */
    public static String labelKategori(String kategori) {
        if (kategori == null || kategori.isEmpty()) return "-";
        return kategori.substring(0, 1).toUpperCase(Locale.ROOT)
                + kategori.substring(1).toLowerCase(Locale.ROOT);
    }

    public static String formatTanggal(Long waktu) {
        if (waktu == null) return "-";
        SimpleDateFormat f = new SimpleDateFormat("dd MMM yyyy, HH:mm", new Locale("id", "ID"));
        return f.format(new Date(waktu));
    }
}