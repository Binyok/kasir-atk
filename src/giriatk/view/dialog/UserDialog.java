package giriatk.view.dialog;

import giriatk.model.Role;
import giriatk.model.User;
import giriatk.service.UserService;
import giriatk.util.Izin;
import giriatk.util.Theme;
import giriatk.util.UiKit;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Window;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

public class UserDialog extends FormDialog {

    private final UserService service = new UserService();
    private final User existing;

    private final JTextField txtNama = UiKit.textField("Nama lengkap");
    private final JTextField txtUsername = UiKit.textField("Username untuk login");
    private final JComboBox<Role> cmbRole = new JComboBox<>(Role.values());
    private final JPasswordField txtPassword = UiKit.passwordField("Minimal 4 karakter");
    private final JCheckBox chkAktif = UiKit.checkBox("Akun aktif dan bisa login", true);
    private final Map<String, JCheckBox> chkIzin = new LinkedHashMap<>();
    private final JLabel lblCatatanIzin = new JLabel();

    public UserDialog(Window owner, User existing) {
        super(owner, existing == null ? "Tambah Pengguna" : "Ubah Pengguna",
                "Tentukan peran dan akses akun pengguna.");
        this.existing = existing;

        cmbRole.setFont(Theme.text(Font.PLAIN, 13));
        cmbRole.setPreferredSize(new Dimension(0, 40));
        cmbRole.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                    boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (value instanceof Role role) {
                    setText(role == Role.OWNER ? "Owner - akses penuh" : "Kasir - akses diatur per akun");
                }
                return this;
            }
        });

        if (existing != null) {
            txtNama.setText(existing.getNamaLengkap());
            txtUsername.setText(existing.getUsername());
            cmbRole.setSelectedItem(existing.getRole());
            chkAktif.setSelected(existing.isAktif());
            txtPassword.putClientProperty("JTextField.placeholderText", "Kosongkan jika tidak diubah");
        }

        addField("Nama lengkap", fieldWidth(txtNama, 340));
        addField("Username", fieldWidth(txtUsername, 340));
        addField("Peran", fieldWidth(cmbRole, 340));
        addField(existing == null ? "Password" : "Password baru", fieldWidth(txtPassword, 340));
        addFullWidth(chkAktif);
        addFullWidth(buildPanelIzin());

        cmbRole.addActionListener(e -> terapkanPeranKeIzin(true));
        terapkanPeranKeIzin(false);

        pack();
        batasiTinggi();
        setLocationRelativeTo(owner);
    }

    private JPanel buildPanelIzin() {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));

        Set<String> awal = existing != null ? existing.izinEfektif() : Izin.DEFAULT_KASIR;

        panel.add(judulIzin("AKSES MENU"));
        for (Izin.Entri entri : Izin.MENU) {
            JCheckBox chk = UiKit.checkBox(entri.label(), awal.contains(entri.kunci()));
            chkIzin.put(entri.kunci(), chk);
            panel.add(chk);
        }
        panel.add(Box.createVerticalStrut(8));
        panel.add(judulIzin("AKSI SENSITIF"));
        for (Izin.Entri entri : Izin.AKSI) {
            JCheckBox chk = UiKit.checkBox(entri.label(), awal.contains(entri.kunci()));
            chkIzin.put(entri.kunci(), chk);
            panel.add(chk);
        }
        panel.add(Box.createVerticalStrut(6));
        lblCatatanIzin.setFont(Theme.text(Font.ITALIC, 11));
        panel.add(lblCatatanIzin);
        return panel;
    }

    private JLabel judulIzin(String teks) {
        JLabel lbl = new JLabel(teks);
        lbl.setFont(Theme.mono(Font.BOLD, 9));
        lbl.setBorder(javax.swing.BorderFactory.createEmptyBorder(6, 0, 4, 0));
        return lbl;
    }

    /** Owner: semua tercentang & terkunci. Kasir: bisa diatur; ganti peran mereset ke preset. */
    private void terapkanPeranKeIzin(boolean dariPerubahanPeran) {
        boolean owner = cmbRole.getSelectedItem() == Role.OWNER;
        if (owner) {
            chkIzin.values().forEach(chk -> {
                chk.setSelected(true);
                chk.setEnabled(false);
            });
            lblCatatanIzin.setText("Owner selalu punya akses penuh ke semua menu dan aksi.");
        } else {
            chkIzin.values().forEach(chk -> chk.setEnabled(true));
            if (dariPerubahanPeran) {
                chkIzin.forEach((kunci, chk) -> chk.setSelected(Izin.DEFAULT_KASIR.contains(kunci)));
            }
            lblCatatanIzin.setText("Menu yang tidak dicentang tidak akan tampil untuk akun ini.");
        }
    }

    @Override
    protected void simpan() {
        User user = existing == null ? new User() : existing;
        user.setNamaLengkap(txtNama.getText().trim());
        user.setUsername(txtUsername.getText().trim());
        user.setRole((Role) cmbRole.getSelectedItem());
        user.setAktif(chkAktif.isSelected());
        if (user.isOwner()) {
            user.setIzin(null);
        } else {
            Set<String> dipilih = new LinkedHashSet<>();
            chkIzin.forEach((kunci, chk) -> {
                if (chk.isSelected()) {
                    dipilih.add(kunci);
                }
            });
            user.setIzin(dipilih);
        }

        String password = new String(txtPassword.getPassword());
        try {
            service.simpan(user, password);
            sukses();
        } catch (SQLException ex) {
            error(ex.getMessage());
        }
    }
}
