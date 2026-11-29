package com.jagakampung.app;

/** Aturan domain email Jaga Kampung: warga cukup mengisi nama, domain ditambahkan aplikasi. */
public final class EmailJaga {

    public static final String DOMAIN = "@jagakampung.com";

    private EmailJaga() {
    }

    /**
     * Melengkapi email. Kalau pengguna sudah menulis "@" (mis. email lama),
     * teks dibiarkan apa adanya supaya akun lama tetap bisa masuk.
     */
    public static String lengkapi(String input) {
        String s = input == null ? "" : input.trim();
        if (s.isEmpty()) return "";
        return s.contains("@") ? s : s + DOMAIN;
    }

    /** Nama email: 3-30 karakter, hanya huruf/angka/titik/garis bawah/strip. */
    public static boolean namaValid(String lokal) {
        return lokal != null && lokal.matches("[A-Za-z0-9._-]{3,30}");
    }
}
