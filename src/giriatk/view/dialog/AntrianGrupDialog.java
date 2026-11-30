package giriatk.view.dialog;

import giriatk.dao.AntrianDao;
import giriatk.model.Antrian;
import giriatk.model.GrupAntrian;
import giriatk.util.Theme;
import giriatk.util.UiKit;

import javax.swing.JLabel;
import javax.swing.JTextField;
import java.awt.Font;
import java.awt.Window;

/**
 * Ubah antrian di level TRANSAKSI. Di sini HANYA nama pelanggan yang bisa
 * diubah (berlaku untuk seluruh jasa dalam transaksi).
 *
 * Jenis jasa, jumlah, dan keterangan ditampilkan sebagai teks biasa yang
 * TIDAK bisa diedit: semuanya mengikuti transaksi asalnya — harga jasa
 * dan qty menentukan total yang sudah dibayar pembeli, jadi mengubahnya
 * di antrian akan membuat antrian tidak cocok dengan transaksi, struk,
 * dan uang yang tercatat. Salah pesan diatasi dengan Void Transaksi di
 * Riwayat lalu membuat transaksi baru.
 */
public class AntrianGrupDialog extends FormDialog {

    private final AntrianDao dao = new AntrianDao();
    private final GrupAntrian grup;

    private final JTextField txtPelanggan = UiKit.textField("Contoh: Budi");

    public AntrianGrupDialog(Window owner, GrupAntrian grup) {
        super(owner, "Ubah Antrian Transaksi",
                "Data jasa terkunci mengikuti transaksi (harga dan totalnya sudah dibayar) —"
                        + " di sini hanya nama pelanggan yang bisa diubah.");
        this.grup = grup;

        String pelanggan = grup.getNamaPelanggan();
        txtPelanggan.setText(pelanggan == null ? "" : pelanggan);
        addField("Nama pelanggan", fieldWidth(txtPelanggan, 340));

        for (Antrian a : grup.getAnak()) {
            String label = (a.getLayananNama() == null ? "Jasa" : a.getLayananNama())
                    + " (qty " + a.getJumlah() + ")";
            JLabel nilai = new JLabel(a.getDeskripsi() == null || a.getDeskripsi().isBlank()
                    ? "—" : a.getDeskripsi());
            nilai.setFont(Theme.text(Font.PLAIN, 13));
            nilai.setForeground(Theme.INK);
            addField(label, nilai);
        }

        pack();
        setLocationRelativeTo(owner);
    }

    @Override
    protected void simpan() {
        String pelanggan = txtPelanggan.getText().trim();
        try {
            for (Antrian a : grup.getAnak()) {
                a.setNamaPelanggan(pelanggan.isEmpty() ? null : pelanggan);
                dao.update(a);
            }
            sukses();
        } catch (Exception ex) {
            error("Gagal menyimpan antrian: " + ex.getMessage());
        }
    }
}
