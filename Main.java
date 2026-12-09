import java.sql.*;
import java.text.SimpleDateFormat;
import java.util.*;

public class Main {
    static Scanner input = new Scanner(System.in);

    public static void main(String[] args) {
        try (Connection conn = KoneksiDB.getConnection()) {
            System.out.println("=== INPUT DATA BARANG ===");
            String id = tanya("ID Barang   : ");
            String nama = tanya("Nama Barang : ");
            double harga = Double.parseDouble(tanya("Harga       : "));
            int stok = Integer.parseInt(tanya("Stok        : "));
            Barang barang = new Barang(id, nama, harga, stok);
            jalankan(conn, "INSERT INTO barang VALUES (?,?,?,?) "
                    + "ON DUPLICATE KEY UPDATE nama_barang=VALUES(nama_barang), "
                    + "harga=VALUES(harga), stok=VALUES(stok)",
                    id, nama, harga, stok);
            System.out.println("Data barang berhasil disimpan!");

            System.out.println("\n=== TRANSAKSI PENJUALAN ===");
            boolean member = !tanya("Kode Member (kosong jika non-member): ").isEmpty();
            boolean paket = tanya("Pilih Paket Bundling? (Y/T): ").equalsIgnoreCase("Y");

            List<Barang> items = new ArrayList<>();
            items.add(barang);
            int jumlah = 1;
            double total;
            if (paket) {
                System.out.println("Pilih Paket:  1. Hemat Sehat (Aqua + Roti) - Rp 8.000");
                Barang roti = new Barang("BRG002", "Roti", 5000, 50);
                jalankan(conn, "INSERT IGNORE INTO barang VALUES (?,?,?,?)",
                        "BRG002", "Roti", 5000, 50);
                items.add(roti);
                total = 8000;
            } else {
                jumlah = Integer.parseInt(tanya("Jumlah Beli : "));
                total = harga * jumlah;
            }
            if (jumlah > stok) {
                System.out.println("Stok tidak mencukupi!");
                return;
            }

            double diskon = member ? total * 0.10 : 0;
            double bayar = total - diskon;
            System.out.println("Total Belanja : " + rp(total));
            System.out.println("Diskon Member : " + rp(diskon));
            System.out.println("Total Bayar   : " + rp(bayar));
            System.out.println("Metode Bayar  : Tunai\n");

            Transaksi transaksi = member ? new PenjualanMember() : new PenjualanReguler();
            transaksi.prosesTransaksi();

            conn.setAutoCommit(false);
            int idTrs;
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO transaksi (total, diskon, total_bayar, metode_pembayaran, status_member) "
                    + "VALUES (?,?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
                isi(ps, total, diskon, bayar, "Tunai", member ? "Member" : "Non");
                ps.executeUpdate();
                ResultSet rs = ps.getGeneratedKeys();
                rs.next();
                idTrs = rs.getInt(1);
            }
            String kode = String.format("TRS%03d", idTrs);
            jalankan(conn, "UPDATE transaksi SET kode_transaksi=? WHERE id_transaksi=?", kode, idTrs);
            for (Barang b : items) {
                jalankan(conn, "INSERT INTO detail_transaksi (id_transaksi, id_barang, jumlah, harga, subtotal) "
                        + "VALUES (?,?,?,?,?)",
                        idTrs, b.getIdBarang(), jumlah, b.getHarga(), b.getHarga() * jumlah);
                jalankan(conn, "UPDATE barang SET stok = stok - ? WHERE id_barang=?",
                        jumlah, b.getIdBarang());
            }
            conn.commit();

            System.out.println("\n=== STRUK TRANSAKSI ===");
            System.out.println("No. Transaksi : " + kode);
            System.out.println("Tanggal       : "
                    + new SimpleDateFormat("dd-MM-yyyy HH:mm:ss").format(new java.util.Date()));
            for (Barang b : items) {
                System.out.println("Item          : " + b.getNamaBarang() + " x " + jumlah);
            }
            System.out.println("Total         : " + rp(total));
            System.out.println("Diskon        : " + rp(diskon));
            System.out.println("Bayar         : " + rp(bayar));
            System.out.println("Terima Kasih...!");
        } catch (SQLException e) {
            System.out.println("Error database: " + e.getMessage());
        }
    }

    static String tanya(String label) {
        System.out.print(label);
        return input.nextLine().trim();
    }

    static String rp(double n) {
        return "Rp " + String.format(new Locale("id", "ID"), "%,.0f", n);
    }

    static void isi(PreparedStatement ps, Object... nilai) throws SQLException {
        for (int i = 0; i < nilai.length; i++) ps.setObject(i + 1, nilai[i]);
    }

    static void jalankan(Connection conn, String sql, Object... nilai) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            isi(ps, nilai);
            ps.executeUpdate();
        }
    }
}