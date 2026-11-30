package giriatk.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Kelompok antrian jasa dari SATU transaksi yang sama.
 *
 * Dulu setiap jasa tampil sebagai baris sendiri di menu Antrian, jadi
 * 1 pelanggan yang membeli 2 jasa dalam 1 transaksi terlihat seperti
 * 2 antrian terpisah. GrupAntrian menyatukannya: satu grup per transaksi
 * (antrian tanpa transaksi — entri manual/legacy — menjadi grup sendiri).
 */
public class GrupAntrian {

    private final String kunci;
    private final List<Antrian> anak = new ArrayList<>();

    private GrupAntrian(String kunci) {
        this.kunci = kunci;
    }

    /**
     * Kelompokkan daftar antrian per transaksi, mempertahankan urutan
     * kemunculan pertama tiap grup dari daftar sumber.
     */
    public static List<GrupAntrian> kelompokkan(List<Antrian> sumber) {
        Map<String, GrupAntrian> map = new LinkedHashMap<>();
        for (Antrian a : sumber) {
            String kunci = a.getTransaksiId() != null
                    ? "TRX#" + a.getTransaksiId()
                    : "SENDIRI#" + a.getId();
            map.computeIfAbsent(kunci, GrupAntrian::new).anak.add(a);
        }
        return new ArrayList<>(map.values());
    }

    public String getKunci() {
        return kunci;
    }

    public List<Antrian> getAnak() {
        return anak;
    }

    public boolean multi() {
        return anak.size() > 1;
    }

    public Antrian pertama() {
        return anak.get(0);
    }

    public String getKodeTransaksi() {
        return anak.isEmpty() ? null : anak.get(0).getKodeTransaksi();
    }

    public String getNamaPelanggan() {
        return anak.isEmpty() ? null : anak.get(0).getNamaPelanggan();
    }

    /** Waktu masuk paling awal di antara jasa-jasa grup ini. */
    public LocalDateTime getWaktuMasuk() {
        LocalDateTime palingAwal = null;
        for (Antrian a : anak) {
            if (a.getWaktuMasuk() != null && (palingAwal == null || a.getWaktuMasuk().isBefore(palingAwal))) {
                palingAwal = a.getWaktuMasuk();
            }
        }
        return palingAwal;
    }

    public int getTotalQty() {
        int total = 0;
        for (Antrian a : anak) {
            total += a.getJumlah();
        }
        return total;
    }

    /**
     * Status ringkas satu grup: DIAMBIL hanya bila semua sudah diambil;
     * PROSES bila ada yang diproses (atau campuran menunggu + selesai);
     * SELESAI bila semua selesai/diambil dan minimal satu selesai;
     * selain itu MENUNGGU.
     */
    public StatusAntrian getStatusAgregat() {
        boolean adaMenunggu = false;
        boolean adaProses = false;
        boolean adaSelesai = false;
        boolean adaDiambil = false;
        for (Antrian a : anak) {
            switch (a.getStatus()) {
                case MENUNGGU -> adaMenunggu = true;
                case PROSES -> adaProses = true;
                case SELESAI -> adaSelesai = true;
                case DIAMBIL -> adaDiambil = true;
            }
        }
        if (adaDiambil && !adaMenunggu && !adaProses && !adaSelesai) {
            return StatusAntrian.DIAMBIL;
        }
        if (adaProses || (adaMenunggu && adaSelesai)) {
            return StatusAntrian.PROSES;
        }
        if (adaSelesai) {
            return StatusAntrian.SELESAI;
        }
        return StatusAntrian.MENUNGGU;
    }
}
