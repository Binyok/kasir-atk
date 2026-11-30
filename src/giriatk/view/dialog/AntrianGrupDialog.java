package giriatk.view.dialog;

import giriatk.dao.AntrianDao;
import giriatk.model.Antrian;
import giriatk.model.GrupAntrian;
import giriatk.util.UiKit;

import javax.swing.JTextField;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;

/**
 * Ubah antrian di level TRANSAKSI: nama pelanggan berlaku untuk seluruh
 * jasa dalam transaksi, keterangan diedit per jasa.
 *
 * Jenis jasa dan jumlah SENGAJA dikunci mengikuti transaksi asalnya:
 * harga jasa dan qty menentukan total yang sudah dibayar pembeli, jadi
 * mengubahnya di antrian akan membuat antrian tidak cocok dengan
 * transaksi, struk, dan uang yang tercatat. Salah pesan diatasi dengan
 * Void Transaksi di Riwayat lalu membuat transaksi baru — sama seperti
 * dialog ubah antrian tunggal yang mengunci layanan dan jumlahnya.
 */
public class AntrianGrupDialog extends FormDialog {

    private final AntrianDao dao = new AntrianDao();
    private final GrupAntrian grup;

    private final JTextField txtPelanggan = UiKit.textField("Contoh: Budi");
    private final List<JTextField> txtDeskripsi = new ArrayList<>();

    public AntrianGrupDialog(Window owner, GrupAntrian grup) {
        super(owner, "Ubah Antrian Transaksi",
                "Jenis jasa & jumlah terkunci mengikuti transaksi (harga dan totalnya sudah dibayar) —"
                        + " yang bisa diubah hanya nama pelanggan dan keterangan per jasa.");
        this.grup = grup;

        String pelanggan = grup.getNamaPelanggan();
        txtPelanggan.setText(pelanggan == null ? "" : pelanggan);
        addField("Nama pelanggan", fieldWidth(txtPelanggan, 340));

        for (Antrian a : grup.getAnak()) {
            JTextField f = UiKit.textField("Keterangan jasa ini");
            f.setText(a.getDeskripsi() == null ? "" : a.getDeskripsi());
            txtDeskripsi.add(f);
            String label = (a.getLayananNama() == null ? "Jasa" : a.getLayananNama())
                    + " (qty " + a.getJumlah() + ")";
            addField(label, fieldWidth(f, 340));
        }

        pack();
        setLocationRelativeTo(owner);
    }

    @Override
    protected void simpan() {
        String pelanggan = txtPelanggan.getText().trim();
        try {
            List<Antrian> anak = grup.getAnak();
            for (int i = 0; i < anak.size(); i++) {
                Antrian a = anak.get(i);
                a.setNamaPelanggan(pelanggan.isEmpty() ? null : pelanggan);
                String deskripsi = txtDeskripsi.get(i).getText().trim();
                a.setDeskripsi(deskripsi.isEmpty() ? null : deskripsi);
                dao.update(a);
            }
            sukses();
        } catch (Exception ex) {
            error("Gagal menyimpan antrian: " + ex.getMessage());
        }
    }
}
