package com.jagakampung.app;

import android.content.Context;

import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;

import java.util.Locale;

/**
 * Satu-satunya sumber warna & label status laporan.
 * Sebelumnya warna status ditulis ulang sebagai hex di 4 activity berbeda,
 * sehingga mudah tidak konsisten. Sekarang semuanya mengambil token jk_st_*.
 */
public final class StatusUi {

    public static final String DILAPORKAN = "dilaporkan";
    public static final String DITINJAU = "ditinjau";
    public static final String DIPROSES = "diproses";
    public static final String SELESAI = "selesai";
    public static final String DITOLAK = "ditolak";

    /** Urutan tetap untuk legenda & batang proporsi. */
    public static final String[] SEMUA = {DILAPORKAN, DITINJAU, DIPROSES, SELESAI, DITOLAK};

    private StatusUi() {
    }

    /** Menormalkan nilai status dari Firebase ke salah satu kunci yang dikenal. */
    public static String kunci(String status) {
        if (status == null) return DILAPORKAN;
        String s = status.trim().toLowerCase(Locale.ROOT);
        if (DITINJAU.equals(s) || DIPROSES.equals(s) || SELESAI.equals(s) || DITOLAK.equals(s)) {
            return s;
        }
        return DILAPORKAN;
    }

    /** "ditinjau" -> "Ditinjau". */
    public static String label(String status) {
        String k = kunci(status);
        return k.substring(0, 1).toUpperCase(Locale.ROOT) + k.substring(1);
    }

    @ColorRes
    public static int warnaTeks(String status) {
        switch (kunci(status)) {
            case DITINJAU: return R.color.jk_st_ditinjau_fg;
            case DIPROSES: return R.color.jk_st_diproses_fg;
            case SELESAI:  return R.color.jk_st_selesai_fg;
            case DITOLAK:  return R.color.jk_st_ditolak_fg;
            default:       return R.color.jk_st_dilaporkan_fg;
        }
    }

    @ColorRes
    public static int warnaLatar(String status) {
        switch (kunci(status)) {
            case DITINJAU: return R.color.jk_st_ditinjau_bg;
            case DIPROSES: return R.color.jk_st_diproses_bg;
            case SELESAI:  return R.color.jk_st_selesai_bg;
            case DITOLAK:  return R.color.jk_st_ditolak_bg;
            default:       return R.color.jk_st_dilaporkan_bg;
        }
    }

    @ColorRes
    public static int warnaBar(String status) {
        switch (kunci(status)) {
            case DITINJAU: return R.color.jk_st_ditinjau_bar;
            case DIPROSES: return R.color.jk_st_diproses_bar;
            case SELESAI:  return R.color.jk_st_selesai_bar;
            case DITOLAK:  return R.color.jk_st_ditolak_bar;
            default:       return R.color.jk_st_dilaporkan_bar;
        }
    }

    /** Latar label status (bg_status_badge + tint warna _bg). */
    public static void gayaiLabel(android.widget.TextView label, String status, Context context) {
        label.setText(label(status));
        label.setTextColor(context.getColor(warnaTeks(status)));
        android.graphics.drawable.Drawable bg =
                context.getDrawable(R.drawable.bg_status_badge).mutate();
        bg.setTint(context.getColor(warnaLatar(status)));
        label.setBackground(bg);
    }

    @DrawableRes
    public static int lencanaRes(String status) {
        switch (kunci(status)) {
            case SELESAI: return R.drawable.bg_badge_hijau;
            case DITOLAK: return R.drawable.bg_badge_merah;
            default:      return R.drawable.bg_badge_kuning;
        }
    }
}
