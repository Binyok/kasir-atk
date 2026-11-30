package giriatk.view.panel;

import giriatk.dao.AntrianDao;
import giriatk.model.Antrian;
import giriatk.model.GrupAntrian;
import giriatk.model.StatusAntrian;
import giriatk.util.Dialogs;
import giriatk.util.Fmt;
import giriatk.util.Icons;
import giriatk.util.Theme;
import giriatk.util.UiKit;
import giriatk.view.dialog.AntrianDialog;
import giriatk.view.dialog.AntrianGrupDialog;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultCellEditor;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

public class AntrianPanel extends BasePanel {

    private static final int KOLOM_STATUS = 5;
    private static final int KOLOM_UBAH = 6;
    private static final int KOLOM_HAPUS = 7;

    private final AntrianDao dao = new AntrianDao();
    private final List<GrupAntrian> grupTampil = new ArrayList<>();
    private final List<Baris> baris = new ArrayList<>();
    /** Kunci grup yang sedang diciutkan (baris rinciannya disembunyikan). */
    private final java.util.Set<String> diciutkan = new java.util.HashSet<>();

    /** Satu baris tabel: baris induk grup (antrian == null) atau baris jasa. */
    private static final class Baris {
        final GrupAntrian grup;
        final Antrian antrian;

        Baris(GrupAntrian grup, Antrian antrian) {
            this.grup = grup;
            this.antrian = antrian;
        }

        boolean header() {
            return antrian == null;
        }
    }

    private final JLabel lblCountMenunggu = new JLabel("0");
    private final JLabel lblCountProses = new JLabel("0");
    private final JLabel lblCountSelesai = new JLabel("0");

    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"Pelanggan", "Layanan Cetak", "Qty", "Keterangan", "Waktu Masuk", "Status Pengerjaan", "", ""}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            // Status diubah di level TRANSAKSI: baris induk grup multi-jasa
            // dan baris transaksi tunggal bisa diedit; baris anak grup tidak
            // (statusnya mengikuti baris induknya).
            return column == KOLOM_STATUS && row >= 0 && row < baris.size()
                    && (baris.get(row).header() || !baris.get(row).grup.multi());
        }

        @Override
        public void setValueAt(Object value, int row, int column) {
            if (column != KOLOM_STATUS || !(value instanceof StatusAntrian baru)) {
                super.setValueAt(value, row, column);
                return;
            }
            if (row < 0 || row >= baris.size()) {
                return;
            }
            if (baris.get(row).header()) {
                if (ubahStatusGrup(baris.get(row).grup, baru)) {
                    super.setValueAt(baru, row, column);
                }
                return;
            }
            Antrian antrian = baris.get(row).antrian;
            if (antrian.getStatus() == baru) {
                return;
            }
            if (!transisiDiizinkan(antrian.getStatus(), baru)) {
                Dialogs.peringatan(AntrianPanel.this, pesanTolak(antrian.getStatus(), baru));
                return;
            }
            try {
                dao.updateStatus(antrian.getId(), baru);
                antrian.setStatus(baru);
                super.setValueAt(baru, row, column);
                SwingUtilities.invokeLater(AntrianPanel.this::reload);
            } catch (Exception ex) {
                Dialogs.error(AntrianPanel.this, "Gagal mengubah status: " + ex.getMessage());
            }
        }
    };

    private final UiKit.AppTable table = new UiKit.AppTable(model);
    private final giriatk.view.component.TabBar filterBar = new giriatk.view.component.TabBar();

    private String filter = "AKTIF";

    public AntrianPanel() {
        super(new BorderLayout());

        JPanel root = new JPanel();
        root.setOpaque(false);
        root.setLayout(new BoxLayout(root, BoxLayout.Y_AXIS));

        // Top Telemetry Queue Chips
        root.add(buildKpiRow());
        root.add(Box.createVerticalStrut(14));

        filterBar.addTab("AKTIF", "Semua Aktif");
        filterBar.addTab("MENUNGGU", "Menunggu");
        filterBar.addTab("PROSES", "Sedang Diproses");
        filterBar.addTab("SELESAI", "Siap Diambil");
        filterBar.addTab("DIAMBIL", "Riwayat Diambil");
        filterBar.setActive("AKTIF");
        filterBar.setOnChange(key -> {
            filter = key;
            reload();
        });

        UiKit.IconButton refresh = new UiKit.IconButton(Icons.Name.REFRESH, Theme.MUTED, 16, true);
        refresh.setToolTipText("Muat ulang data");
        refresh.addActionListener(e -> reload());
        JPanel kanan = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        kanan.setOpaque(false);
        kanan.add(refresh);

        JPanel toolbar = new JPanel(new BorderLayout());
        toolbar.setOpaque(false);
        toolbar.add(filterBar, BorderLayout.CENTER);
        toolbar.add(kanan, BorderLayout.EAST);

        table.getColumnModel().getColumn(0).setCellRenderer(new RendererBaris(SwingConstants.LEFT, true));
        table.getColumnModel().getColumn(1).setCellRenderer(new RendererBaris(SwingConstants.LEFT, false));
        table.getColumnModel().getColumn(2).setCellRenderer(new RendererBaris(SwingConstants.CENTER, false));
        table.getColumnModel().getColumn(3).setCellRenderer(new RendererBaris(SwingConstants.LEFT, false));
        table.getColumnModel().getColumn(4).setCellRenderer(new RendererBaris(SwingConstants.LEFT, false));
        table.getColumnModel().getColumn(KOLOM_STATUS).setCellRenderer(new RendererStatus());
        pasangRendererAksi(KOLOM_UBAH, Icons.Name.EDIT, Theme.INK_SOFT);
        pasangRendererAksi(KOLOM_HAPUS, Icons.Name.TRASH, Theme.DANGER);

        JComboBox<StatusAntrian> combo = new JComboBox<>(StatusAntrian.values());
        combo.setFont(Theme.text(Font.PLAIN, 13));
        combo.setBackground(Theme.SURFACE_ELEVATED);
        combo.setForeground(Theme.INK);
        combo.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                    boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (value instanceof StatusAntrian s) {
                    setText("  " + labelStatus(s));
                }
                setBackground(isSelected ? Theme.SURFACE_HOVER : Theme.SURFACE_ELEVATED);
                setForeground(isSelected ? Theme.ACCENT : Theme.INK);
                return this;
            }
        });
        DefaultCellEditor editor = new DefaultCellEditor(combo);
        editor.setClickCountToStart(1);
        table.getColumnModel().getColumn(KOLOM_STATUS).setCellEditor(editor);
        table.getColumnModel().getColumn(KOLOM_STATUS).setMinWidth(130);
        table.getColumnModel().getColumn(KOLOM_STATUS).setPreferredWidth(140);

        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int row = table.rowAtPoint(e.getPoint());
                int col = table.columnAtPoint(e.getPoint());
                if (row < 0) {
                    return;
                }
                int modelRow = table.convertRowIndexToModel(row);
                if (modelRow < 0 || modelRow >= baris.size()) {
                    return;
                }
                Baris b = baris.get(modelRow);
                if (b.header()) {
                    // Baris induk grup = level transaksi: status diubah lewat
                    // editor combo, ubah/hapus berlaku untuk seluruh grup.
                    if (col == KOLOM_STATUS) {
                        return;
                    }
                    if (col == KOLOM_UBAH) {
                        ubahGrup(b.grup);
                        return;
                    }
                    if (col == KOLOM_HAPUS) {
                        hapusGrup(b.grup);
                        return;
                    }
                    // Klik di sel lain baris induk: buka / ciutkan rinciannya.
                    if (!diciutkan.remove(b.grup.getKunci())) {
                        diciutkan.add(b.grup.getKunci());
                    }
                    susunBaris();
                    return;
                }
                if (col == KOLOM_STATUS) {
                    return;
                }
                if (b.grup.multi()) {
                    // Anak grup: tampil saja — semua aksi ada di baris induk.
                    return;
                }
                if (col == KOLOM_UBAH) {
                    ubah(b.antrian);
                } else if (col == KOLOM_HAPUS) {
                    hapus(b.antrian);
                }
            }
        });

        UiKit.SurfacePanel card = new UiKit.SurfacePanel(new BorderLayout(0, 12));
        card.setBorder(BorderFactory.createEmptyBorder(16, 20, 18, 20));
        card.add(toolbar, BorderLayout.NORTH);

        table.setEmptyState("Tidak ada antrian pengerjaan", "Antrian jasa print/cetak baru akan otomatis muncul di sini.");
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        card.add(scroll, BorderLayout.CENTER);
        
        root.add(card);

        add(pageHeader("Antrian Jasa Cetak", "Pantau dan perbarui status pengerjaan print, fotokopi, jilid, dan laminating."),
                BorderLayout.NORTH);
        add(root, BorderLayout.CENTER);
    }

    private JPanel buildKpiRow() {
        JPanel row = new JPanel(new GridLayout(1, 3, 14, 0));
        row.setOpaque(false);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 74));
        row.setPreferredSize(new Dimension(0, 74));

        row.add(kpiCard("ANTRIAN MENUNGGU", lblCountMenunggu, Theme.AMBER_FG, "Belum mulai diproses"));
        row.add(kpiCard("SEDANG PROSES", lblCountProses, Theme.BLUE_FG, "Sedang dalam pengerjaan"));
        row.add(kpiCard("SELESAI / SIAP DIAMBIL", lblCountSelesai, Theme.GREEN_FG, "Menunggu diambil pelanggan"));
        return row;
    }

    private UiKit.SurfacePanel kpiCard(String label, JLabel valueLabel, Color accent, String sub) {
        UiKit.SurfacePanel card = card(new BorderLayout());
        card.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        
        JLabel t = new JLabel(label);
        t.setFont(Theme.mono(Font.BOLD, 10));
        t.setForeground(Theme.MUTED);
        top.add(t, BorderLayout.WEST);

        JLabel dot = new JLabel("●");
        dot.setFont(Theme.text(Font.PLAIN, 12));
        dot.setForeground(accent);
        top.add(dot, BorderLayout.EAST);
        card.add(top, BorderLayout.NORTH);

        JPanel bot = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        bot.setOpaque(false);
        valueLabel.setFont(Theme.mono(Font.BOLD, 18));
        valueLabel.setForeground(accent);
        
        JLabel s = new JLabel(sub);
        s.setFont(Theme.text(Font.PLAIN, 11));
        s.setForeground(Theme.FAINT);

        bot.add(valueLabel);
        bot.add(s);
        card.add(bot, BorderLayout.CENTER);
        return card;
    }

    @Override
    public void onShow() {
        reload();
    }

    private Window owner() {
        return SwingUtilities.getWindowAncestor(this);
    }

    private void reload() {
        try {
            List<Antrian> semua = dao.findAll();

            int cMenunggu = 0;
            int cProses = 0;
            int cSelesai = 0;
            for (Antrian a : semua) {
                if (a.getStatus() == StatusAntrian.MENUNGGU) cMenunggu++;
                else if (a.getStatus() == StatusAntrian.PROSES) cProses++;
                else if (a.getStatus() == StatusAntrian.SELESAI) cSelesai++;
            }

            lblCountMenunggu.setText(String.valueOf(cMenunggu));
            lblCountProses.setText(String.valueOf(cProses));
            lblCountSelesai.setText(String.valueOf(cSelesai));

            // Kelompokkan per transaksi: 1 pelanggan dengan 2 jasa dalam
            // 1 transaksi tampil sebagai SATU grup (baris induk yang bisa
            // dibuka/diciutkan), bukan baris-baris terpisah. Grup lolos
            // filter bila salah satu jasanya cocok dengan tab aktif.
            grupTampil.clear();
            for (GrupAntrian g : GrupAntrian.kelompokkan(semua)) {
                for (Antrian a : g.getAnak()) {
                    if (cocokFilter(a)) {
                        grupTampil.add(g);
                        break;
                    }
                }
            }
            susunBaris();
        } catch (Exception ex) {
            Dialogs.error(this, "Gagal memuat antrian: " + ex.getMessage());
        }
    }

    /** Susun ulang baris tabel dari grupTampil (tanpa query database). */
    private void susunBaris() {
        baris.clear();
        model.setRowCount(0);
        for (GrupAntrian g : grupTampil) {
            if (!g.multi()) {
                tambahBarisAnak(g, g.pertama(), false);
                continue;
            }
            baris.add(new Baris(g, null));
            boolean terbuka = !diciutkan.contains(g.getKunci());
            String kode = g.getKodeTransaksi();
            model.addRow(new Object[]{
                (terbuka ? "▼  " : "▶  ") + namaTampil(g.getNamaPelanggan()),
                (kode == null || kode.isBlank() ? "Satu transaksi" : kode) + " — " + g.getAnak().size() + " jasa",
                g.getTotalQty(),
                terbuka ? "Klik untuk menutup rincian" : "Klik untuk melihat rincian jasa",
                Fmt.tanggalWaktu(g.getWaktuMasuk()),
                g.getStatusAgregat(),
                "",
                ""
            });
            if (terbuka) {
                for (Antrian a : g.getAnak()) {
                    tambahBarisAnak(g, a, true);
                }
            }
        }
    }

    private void tambahBarisAnak(GrupAntrian g, Antrian a, boolean anakGrup) {
        baris.add(new Baris(g, a));
        model.addRow(new Object[]{
            anakGrup ? "" : namaTampil(a.getNamaPelanggan()),
            (anakGrup ? "•  " : "") + (a.getLayananNama() == null ? "-" : a.getLayananNama()),
            a.getJumlah(),
            a.getDeskripsi() == null ? "-" : a.getDeskripsi(),
            Fmt.tanggalWaktu(a.getWaktuMasuk()),
            anakGrup ? "" : a.getStatus(),
            "",
            ""
        });
    }

    /**
     * Badge status hanya untuk baris induk grup dan transaksi tunggal.
     * Baris anak grup TIDAK menampilkan status per item — status diatur
     * dan ditampilkan di level transaksinya (baris induk).
     */
    private class RendererStatus extends DefaultTableCellRenderer {
        private final UiKit.BadgeRenderer badge = new UiKit.BadgeRenderer();
        private final JLabel kosong = new JLabel("");

        @Override
        public Component getTableCellRendererComponent(javax.swing.JTable table, Object value,
                boolean isSelected, boolean hasFocus, int row, int column) {
            int modelRow = row < 0 ? -1 : table.convertRowIndexToModel(row);
            if (modelRow >= 0 && modelRow < baris.size()
                    && !baris.get(modelRow).header() && baris.get(modelRow).grup.multi()) {
                return kosong;
            }
            return badge.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
        }
    }

    private String namaTampil(String nama) {
        return nama == null || nama.isBlank() ? "Umum" : nama;
    }

    private void pasangRendererAksi(int kolom, Icons.Name ikon, Color warna) {
        table.getColumnModel().getColumn(kolom).setCellRenderer(rendererAksi(ikon, warna));
        table.getColumnModel().getColumn(kolom).setMinWidth(46);
        table.getColumnModel().getColumn(kolom).setMaxWidth(54);
        table.getColumnModel().getColumn(kolom).setPreferredWidth(50);
    }

    /**
     * Ikon aksi (ubah/hapus) digambar lebih besar dan jelas (19px) di
     * baris induk grup dan baris transaksi tunggal — dan TIDAK digambar
     * di baris anak grup, karena semua aksi anak diatur dari induknya.
     */
    private DefaultTableCellRenderer rendererAksi(Icons.Name ikon, Color warna) {
        return new DefaultTableCellRenderer() {
            private boolean sembunyikan = false;

            private final JPanel sel = new JPanel() {
                @Override
                protected void paintComponent(java.awt.Graphics g) {
                    super.paintComponent(g);
                    if (sembunyikan) {
                        return;
                    }
                    java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
                    g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
                            java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                    int ukuran = 19;
                    g2.translate((getWidth() - ukuran) / 2, (getHeight() - ukuran) / 2);
                    Icons.paint(g2, ikon, ukuran, warna);
                    g2.dispose();
                }
            };

            {
                sel.setOpaque(false);
            }

            @Override
            public Component getTableCellRendererComponent(javax.swing.JTable table, Object value,
                    boolean isSelected, boolean hasFocus, int row, int column) {
                int modelRow = row < 0 ? -1 : table.convertRowIndexToModel(row);
                sembunyikan = modelRow >= 0 && modelRow < baris.size()
                        && !baris.get(modelRow).header() && baris.get(modelRow).grup.multi();
                return sel;
            }
        };
    }

    /** Renderer yang menebalkan + meninting baris induk grup. */
    private class RendererBaris extends UiKit.PaddedRenderer {

        RendererBaris(int alignment, boolean bold) {
            super(alignment, bold);
        }

        @Override
        public Component getTableCellRendererComponent(javax.swing.JTable table, Object value,
                boolean isSelected, boolean hasFocus, int row, int column) {
            Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            int modelRow = row < 0 ? -1 : table.convertRowIndexToModel(row);
            boolean header = modelRow >= 0 && modelRow < baris.size() && baris.get(modelRow).header();
            if (!isSelected) {
                c.setBackground(header ? Theme.SURFACE_ELEVATED : table.getBackground());
            }
            if (header) {
                c.setFont(Theme.text(Font.BOLD, 13));
            }
            return c;
        }
    }

    private boolean cocokFilter(Antrian a) {
        switch (filter) {
            case "SEMUA":
                return true;
            case "AKTIF":
                return a.getStatus() == StatusAntrian.MENUNGGU || a.getStatus() == StatusAntrian.PROSES || a.getStatus() == StatusAntrian.SELESAI;
            default:
                return a.getStatus().name().equals(filter);
        }
    }

    /**
     * Ubah status SELURUH jasa dalam satu transaksi sekaligus (dari combo
     * di baris induk). Transisi harus sah untuk setiap jasa — bila satu
     * jasa saja tidak boleh (mis. sudah DIAMBIL, atau mau dilompat ke
     * DIAMBIL padahal belum SELESAI), seluruh perubahan dibatalkan.
     */
    private boolean ubahStatusGrup(GrupAntrian grup, StatusAntrian baru) {
        for (Antrian anak : grup.getAnak()) {
            if (anak.getStatus() != baru && !transisiDiizinkan(anak.getStatus(), baru)) {
                Dialogs.peringatan(this, pesanTolak(anak.getStatus(), baru));
                return false;
            }
        }
        try {
            for (Antrian anak : grup.getAnak()) {
                if (anak.getStatus() != baru) {
                    dao.updateStatus(anak.getId(), baru);
                    anak.setStatus(baru);
                }
            }
            SwingUtilities.invokeLater(this::reload);
            return true;
        } catch (Exception ex) {
            Dialogs.error(this, "Gagal mengubah status: " + ex.getMessage());
            return false;
        }
    }

    private boolean transisiDiizinkan(StatusAntrian dari, StatusAntrian ke) {
        if (dari == ke) {
            return true;
        }
        if (dari == StatusAntrian.DIAMBIL) {
            return false;
        }
        if (ke == StatusAntrian.DIAMBIL) {
            return dari == StatusAntrian.SELESAI;
        }
        return true;
    }

    private String pesanTolak(StatusAntrian dari, StatusAntrian ke) {
        if (dari == StatusAntrian.DIAMBIL) {
            return "Pesanan sudah diambil oleh pelanggan.\nStatus tidak dapat diubah kembali.";
        }
        return "Status \"Diambil\" hanya bisa dipilih setelah status pengerjaan \"Selesai\".";
    }

    private String labelStatus(StatusAntrian status) {
        switch (status) {
            case MENUNGGU:
                return "Menunggu";
            case PROSES:
                return "Sedang Proses";
            case SELESAI:
                return "Selesai";
            default:
                return "Sudah Diambil";
        }
    }

    private void ubah(Antrian antrian) {
        AntrianDialog dialog = new AntrianDialog(owner(), antrian);
        dialog.setVisible(true);
        if (dialog.isTersimpan()) {
            reload();
        }
    }

    private void hapus(Antrian antrian) {
        String nama = antrian.getNamaPelanggan() == null || antrian.getNamaPelanggan().isBlank()
                ? "antrian ini" : "antrian " + antrian.getNamaPelanggan();
        String pesan = "Hapus data " + nama + "?";
        if (antrian.getTransaksiId() != null) {
            // Antrian dari transaksi: menghapusnya TIDAK membatalkan
            // penjualan — uang tetap tercatat. Jelaskan sebelum benar-benar
            // dihapus supaya tidak disangka pesanan ikut batal.
            pesan += "\n\nAntrian ini berasal dari transaksi penjualan. Menghapusnya HANYA"
                    + " menghilangkan antrian pengerjaan — uang pembeli tetap tercatat"
                    + " sebagai penjualan di Riwayat & Laporan dan tidak otomatis kembali."
                    + "\nKalau pesanannya memang batal, batalkan lewat Void Transaksi"
                    + " di menu Riwayat (uang keluar dari laporan, stok barang kembali,"
                    + " antrian ini ikut terhapus otomatis).";
        }
        if (!Dialogs.konfirmasi(this, pesan)) {
            return;
        }
        try {
            dao.delete(antrian.getId());
            reload();
        } catch (Exception ex) {
            Dialogs.error(this, "Gagal menghapus antrian: " + ex.getMessage());
        }
    }

    /** Ubah satu transaksi utuh: nama pelanggan + keterangan tiap jasanya. */
    private void ubahGrup(GrupAntrian grup) {
        AntrianGrupDialog dialog = new AntrianGrupDialog(owner(), grup);
        dialog.setVisible(true);
        if (dialog.isTersimpan()) {
            reload();
        }
    }

    /** Hapus SELURUH jasa dalam satu transaksi sekaligus. */
    private void hapusGrup(GrupAntrian grup) {
        String kode = grup.getKodeTransaksi() == null || grup.getKodeTransaksi().isBlank()
                ? "transaksi ini" : "transaksi " + grup.getKodeTransaksi();
        if (!Dialogs.konfirmasi(this, "Hapus SELURUH antrian " + kode
                + " (" + grup.getAnak().size() + " jasa)?"
                + "\n\nIni HANYA menghapus antrian pengerjaan — uang pembeli tetap tercatat"
                + " sebagai penjualan di Riwayat & Laporan dan tidak otomatis kembali."
                + "\nKalau pesanannya memang batal, batalkan lewat Void Transaksi"
                + " di menu Riwayat (uang keluar dari laporan, stok barang kembali,"
                + " antrian ini ikut terhapus otomatis).")) {
            return;
        }
        try {
            for (Antrian anak : grup.getAnak()) {
                dao.delete(anak.getId());
            }
            reload();
        } catch (Exception ex) {
            Dialogs.error(this, "Gagal menghapus antrian: " + ex.getMessage());
        }
    }
}
