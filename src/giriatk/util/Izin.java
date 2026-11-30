package giriatk.util;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Katalog izin per akun. Izin menu memakai kunci halaman yang sama dengan
 * MainFrame ("dashboard", "transaksi", ...); izin aksi memakai kunci sendiri
 * ("void", "koreksi", "hapus", "backup").
 *
 * Semantik penyimpanan di kolom users.izin:
 * - NULL  = belum pernah diatur -> kasir memakai DEFAULT_KASIR.
 * - teks  = daftar izin eksplisit (dipisah koma), termasuk string kosong
 *           yang berarti tidak diberi izin apa pun.
 * Owner selalu punya semua izin, kolomnya diabaikan.
 */
public final class Izin {

    public record Entri(String kunci, String label) {
    }

    public static final String VOID = "void";
    public static final String KOREKSI = "koreksi";
    public static final String HAPUS = "hapus";
    public static final String BACKUP = "backup";

    public static final List<Entri> MENU = List.of(
            new Entri("dashboard", "Dashboard"),
            new Entri("transaksi", "Transaksi (POS)"),
            new Entri("antrian", "Antrian Jasa"),
            new Entri("riwayat", "Riwayat Transaksi"),
            new Entri("stok", "Stok & Barang"),
            new Entri("layanan", "Layanan Jasa"),
            new Entri("laporan", "Laporan"),
            new Entri("pengguna", "Pengguna"),
            new Entri("pengaturan", "Pengaturan"));

    public static final List<Entri> AKSI = List.of(
            new Entri(VOID, "Void transaksi"),
            new Entri(KOREKSI, "Koreksi stok / catat barang rusak"),
            new Entri(HAPUS, "Hapus data (barang, kategori, layanan)"),
            new Entri(BACKUP, "Backup database"));

    /** Izin bawaan kasir yang kolom izinnya belum pernah diatur (NULL). */
    public static final Set<String> DEFAULT_KASIR = Set.of("dashboard", "transaksi", "antrian", "riwayat");

    private Izin() {
    }

    public static Set<String> semua() {
        Set<String> set = new LinkedHashSet<>();
        for (Entri e : MENU) {
            set.add(e.kunci());
        }
        for (Entri e : AKSI) {
            set.add(e.kunci());
        }
        return set;
    }

    /** Parse CSV kolom izin. Mengembalikan null bila csv null (belum diatur). */
    public static Set<String> parse(String csv) {
        if (csv == null) {
            return null;
        }
        Set<String> set = new LinkedHashSet<>();
        for (String bagian : csv.split(",")) {
            String kunci = bagian.trim();
            if (!kunci.isEmpty()) {
                set.add(kunci);
            }
        }
        return set;
    }

    public static String gabung(Set<String> izin) {
        if (izin == null) {
            return null;
        }
        return String.join(",", izin);
    }
}
