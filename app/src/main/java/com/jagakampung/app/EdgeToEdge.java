package com.jagakampung.app;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * Penanganan edge-to-edge.
 *
 * Sejak Android 15 (API 35) aplikasi WAJIB menggambar menembus status bar, dan
 * pada Android 16 opsi opt-out sudah tidak dihormati. Kalau inset tidak dipakai,
 * judul halaman menempel ke langit-langit layar dan menabrak jam/baterai.
 *
 * Dua mode:
 *  - padRoot()   : seluruh root digeser sebesar inset (halaman biasa)
 *  - padHeader() : header berwarna tetap menyentuh tepi atas, isinya digeser
 *                  (dipakai halaman dengan header penuh warna seperti Home)
 */
public final class EdgeToEdge {

    private EdgeToEdge() {
    }

    /** Root view dari layout activity (anak pertama android.R.id.content). */
    private static View rootOf(Activity activity) {
        ViewGroup content = activity.findViewById(android.R.id.content);
        if (content == null || content.getChildCount() == 0) return null;
        return content.getChildAt(0);
    }

    /**
     * Geser seluruh isi halaman ke bawah status bar dan ke atas navigation bar.
     *
     * @param ikonGelap true kalau latar status bar terang (ikon jam/baterai jadi gelap)
     */
    public static void padRoot(final Activity activity, final boolean ikonGelap) {
        final View root = rootOf(activity);
        if (root == null) return;

        aturIkon(activity, root, ikonGelap);

        final int kiri = root.getPaddingLeft();
        final int atas = root.getPaddingTop();
        final int kanan = root.getPaddingRight();
        final int bawah = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(kiri + bars.left, atas + bars.top, kanan + bars.right, bawah + bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
        ViewCompat.requestApplyInsets(root);
    }

    /**
     * Header berwarna dibiarkan menembus tepi atas; hanya isi header yang digeser
     * sebesar inset atas, sehingga warna header tetap penuh sampai langit-langit.
     */
    public static void padHeader(final Activity activity, int headerId, boolean ikonGelap) {
        final View root = rootOf(activity);
        final View header = activity.findViewById(headerId);
        if (root == null) return;

        aturIkon(activity, root, ikonGelap);

        final int rKiri = root.getPaddingLeft();
        final int rKanan = root.getPaddingRight();
        final int rBawah = root.getPaddingBottom();

        final int hKiri = header == null ? 0 : header.getPaddingLeft();
        final int hAtas = header == null ? 0 : header.getPaddingTop();
        final int hKanan = header == null ? 0 : header.getPaddingRight();
        final int hBawah = header == null ? 0 : header.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            // Header menembus tepi atas: padding dalamnya ditambah setinggi status bar.
            if (header != null) {
                header.setPadding(hKiri + bars.left, hAtas + bars.top, hKanan + bars.right, hBawah);
            }
            // Root hanya diberi inset kiri/kanan/bawah supaya nav bar tidak menutupi tombol.
            v.setPadding(rKiri + bars.left, 0, rKanan + bars.right, rBawah + bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
        ViewCompat.requestApplyInsets(root);
    }

    private static void aturIkon(Activity activity, View root, boolean ikonGelap) {
        try {
            WindowCompat.getInsetsController(activity.getWindow(), root)
                    .setAppearanceLightStatusBars(ikonGelap);
            WindowCompat.getInsetsController(activity.getWindow(), root)
                    .setAppearanceLightNavigationBars(true);
        } catch (Exception abaikan) {
            // sebagian perangkat/API tidak mendukung; tampilan tetap jalan
        }
    }
}
