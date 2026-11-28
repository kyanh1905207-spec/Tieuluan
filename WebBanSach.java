import com.sun.net.httpserver.*;
import java.io.*;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.*;
import java.util.*;

abstract class Sach {
    private String MaSach;
    private String TenSach;
    private String TacGia;
    private double GiaTien;
    public Sach(String MaSach, String TenSach, String TacGia, double GiaTien) {
        this.MaSach = MaSach;
        this.TenSach = TenSach;
        this.TacGia = TacGia;
        this.GiaTien = GiaTien;
    }
    public String LayMaSach() { return MaSach; }
    public String LayTenSach() { return TenSach; }
    public String LayTacGia() { return TacGia; }
    public double LayGiaTien() { return GiaTien; }
    public abstract String ChuyenThanhJson();
}

class SachVatLy extends Sach {
    private double TrongLuong;
    private int SoLuongKho;
    public SachVatLy(String MaSach, String TenSach, String TacGia, double GiaTien,
                     double TrongLuong, int SoLuongKho) {
        super(MaSach, TenSach, TacGia, GiaTien);
        this.TrongLuong = TrongLuong;
        this.SoLuongKho = SoLuongKho;
    }
    public String ChuyenThanhJson() {
        return String.format(Locale.US,
            "{\"maSach\":\"%s\",\"tenSach\":\"%s\",\"tacGia\":\"%s\",\"giaTien\":%.0f," +
            "\"loaiSach\":\"VAT_LY\",\"trongLuong\":%.1f,\"soLuongKho\":%d}",
            LayMaSach(), LayTenSach(), LayTacGia(), LayGiaTien(), TrongLuong, SoLuongKho);
    }
}

class SachDienTu extends Sach {
    private String DinhDang;
    private double DungLuongMB;
    public SachDienTu(String MaSach, String TenSach, String TacGia, double GiaTien,
                      String DinhDang, double DungLuongMB) {
        super(MaSach, TenSach, TacGia, GiaTien);
        this.DinhDang = DinhDang;
        this.DungLuongMB = DungLuongMB;
    }
    public String ChuyenThanhJson() {
        return String.format(Locale.US,
            "{\"maSach\":\"%s\",\"tenSach\":\"%s\",\"tacGia\":\"%s\",\"giaTien\":%.0f," +
            "\"loaiSach\":\"DIEN_TU\",\"dinhDang\":\"%s\",\"dungLuongMB\":%.1f}",
            LayMaSach(), LayTenSach(), LayTacGia(), LayGiaTien(), DinhDang, DungLuongMB);
    }
}

class KetNoiSQL {
    private static final String DUONG_DAN_CSDL =
        "jdbc:sqlserver://localhost\\SQLEXPRESS;databaseName=bookstore;" +
        "integratedSecurity=true;encrypt=true;trustServerCertificate=true;";

    public static Connection LayKetNoi() throws SQLException {
        return DriverManager.getConnection(DUONG_DAN_CSDL);
    }
}

public class WebBanSach {
    public static void main(String[] args) throws Exception {
        HttpServer MayChu = HttpServer.create(new InetSocketAddress(8080), 0);
        MayChu.createContext("/", TraoDoi -> {
            String DuongDan = TraoDoi.getRequestURI().getPath();
            if ("/".equals(DuongDan)) {
                byte[] NoiDungHtml = Files.readAllBytes(Paths.get("index.html"));
                TraoDoi.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
                TraoDoi.sendResponseHeaders(200, NoiDungHtml.length);
                try (OutputStream LuongRa = TraoDoi.getResponseBody()) {
                    LuongRa.write(NoiDungHtml);
                }
            } else {
                String TenFile = DuongDan.substring(1);
                Path DuongDanFile = Paths.get(TenFile);
                if (Files.exists(DuongDanFile) && (TenFile.endsWith(".jpg") || TenFile.endsWith(".png") || TenFile.endsWith(".jpeg"))) {
                    byte[] DuLieuAnh = Files.readAllBytes(DuongDanFile);
                    TraoDoi.getResponseHeaders().set("Content-Type", TenFile.endsWith(".png") ? "image/png" : "image/jpeg");
                    TraoDoi.sendResponseHeaders(200, DuLieuAnh.length);
                    try (OutputStream LuongRa = TraoDoi.getResponseBody()) {
                        LuongRa.write(DuLieuAnh);
                    }
                } else {
                    TraoDoi.sendResponseHeaders(404, -1);
                }
            }
        });
        MayChu.createContext("/api/sach", TraoDoi -> {
            List<Sach> DanhSachSach = new ArrayList<>();
            try (Connection KetNoi = KetNoiSQL.LayKetNoi();
                 Statement CauLenh = KetNoi.createStatement();
                 ResultSet KetQua = CauLenh.executeQuery("SELECT * FROM Sach")) {
                while (KetQua.next()) {
                    String LoaiSach = KetQua.getString("loaiSach");
                    if ("VAT_LY".equals(LoaiSach)) {
                        DanhSachSach.add(new SachVatLy(
                            KetQua.getString("maSach"), KetQua.getString("tenSach"),
                            KetQua.getString("tacGia"), KetQua.getDouble("giaTien"),
                            KetQua.getDouble("trongLuong"), KetQua.getInt("soLuongKho")
                        ));
                    } else {
                        DanhSachSach.add(new SachDienTu(
                            KetQua.getString("maSach"), KetQua.getString("tenSach"),
                            KetQua.getString("tacGia"), KetQua.getDouble("giaTien"),
                            KetQua.getString("dinhDang"), KetQua.getDouble("dungLuongMB")
                        ));
                    }
                }
            } catch (Exception Loi) {
                GuiJson(TraoDoi, 500, "{\"loi\":\"" + Loi.getMessage().replace("\"", "'") + "\"}");
                return;
            }
            StringBuilder ChuoiJson = new StringBuilder("[");
            for (int i = 0; i < DanhSachSach.size(); i++) {
                ChuoiJson.append(DanhSachSach.get(i).ChuyenThanhJson());
                if (i < DanhSachSach.size() - 1) ChuoiJson.append(",");
            }
            ChuoiJson.append("]");
            GuiJson(TraoDoi, 200, ChuoiJson.toString());
        });
        MayChu.createContext("/api/dangky", TraoDoi -> {
            Map<String, String> DuLieu = TachDuLieuForm(DocNoiDungGuiLen(TraoDoi));
            try (Connection KetNoi = KetNoiSQL.LayKetNoi();
                 PreparedStatement CauLenh = KetNoi.prepareStatement(
                     "INSERT INTO KhachHang(hoTen, email, tenDangNhap, matKhau) VALUES(?,?,?,?)",
                     Statement.RETURN_GENERATED_KEYS)) {
                CauLenh.setString(1, DuLieu.get("hoTen"));
                CauLenh.setString(2, DuLieu.get("email"));
                CauLenh.setString(3, DuLieu.get("tenDangNhap"));
                CauLenh.setString(4, DuLieu.get("matKhau"));
                CauLenh.executeUpdate();

                ResultSet KhoaMoi = CauLenh.getGeneratedKeys();
                int MaKH = KhoaMoi.next() ? KhoaMoi.getInt(1) : 0;
                GuiJson(TraoDoi, 200, "{\"maKH\":" + MaKH + ",\"hoTen\":\"" + DuLieu.get("hoTen") + "\"}");
            } catch (Exception Loi) {
                GuiJson(TraoDoi, 400, "{\"loi\":\"Email hoặc tên đăng nhập đã tồn tại!\"}");
            }
        });
        MayChu.createContext("/api/thanhtoan", TraoDoi -> {
            Map<String, String> DuLieu = TachDuLieuForm(DocNoiDungGuiLen(TraoDoi));
            int MaKH = Integer.parseInt(DuLieu.get("maKH"));
            String[] DanhSachMaSach = DuLieu.get("danhSachMa").split(",");
            try (Connection KetNoi = KetNoiSQL.LayKetNoi()) {
                double TongTien = 0;
                boolean CoSachVatLy = false;
                for (String MaSach : DanhSachMaSach) {
                    PreparedStatement LenhTim = KetNoi.prepareStatement("SELECT giaTien, loaiSach FROM Sach WHERE maSach=?");
                    LenhTim.setString(1, MaSach);
                    ResultSet KetQua = LenhTim.executeQuery();
                    if (KetQua.next()) {
                        TongTien += KetQua.getDouble("giaTien");
                        if ("VAT_LY".equals(KetQua.getString("loaiSach"))) CoSachVatLy = true;
                    }
                }
                String TrangThai = CoSachVatLy ? "CHO_XAC_NHAN" : "HOAN_THANH";
                int MaDonHang = 0;
                PreparedStatement LenhTaoDon = KetNoi.prepareStatement(
                    "INSERT INTO DonHang(maKH, tongTien, trangThai) VALUES(?,?,?)",
                    Statement.RETURN_GENERATED_KEYS);
                LenhTaoDon.setInt(1, MaKH);
                LenhTaoDon.setDouble(2, TongTien);
                LenhTaoDon.setString(3, TrangThai);
                LenhTaoDon.executeUpdate();
                ResultSet KhoaDon = LenhTaoDon.getGeneratedKeys();
                if (KhoaDon.next()) MaDonHang = KhoaDon.getInt(1);
                for (String MaSach : DanhSachMaSach) {
                    PreparedStatement LenhTim = KetNoi.prepareStatement("SELECT giaTien, loaiSach FROM Sach WHERE maSach=?");
                    LenhTim.setString(1, MaSach);
                    ResultSet KetQua = LenhTim.executeQuery();
                    if (KetQua.next()) {
                        double Gia = KetQua.getDouble("giaTien");
                        String Loai = KetQua.getString("loaiSach");
                        PreparedStatement LenhChiTiet = KetNoi.prepareStatement(
                            "INSERT INTO ChiTietDonHang(maDonHang, maSach, soLuong, donGia) VALUES(?,?,1,?)");
                        LenhChiTiet.setInt(1, MaDonHang);
                        LenhChiTiet.setString(2, MaSach);
                        LenhChiTiet.setDouble(3, Gia);
                        LenhChiTiet.executeUpdate();
                        if ("DIEN_TU".equals(Loai)) {
                            PreparedStatement LenhTuSach = KetNoi.prepareStatement(
                                "IF NOT EXISTS (SELECT 1 FROM TuSachDienTu WHERE maKH=? AND maSach=?) " +
                                "INSERT INTO TuSachDienTu(maKH, maSach) VALUES(?,?)");
                            LenhTuSach.setInt(1, MaKH); LenhTuSach.setString(2, MaSach);
                            LenhTuSach.setInt(3, MaKH); LenhTuSach.setString(4, MaSach);
                            LenhTuSach.executeUpdate();
                        }
                    }
                }
                GuiJson(TraoDoi, 200, "{\"maDonHang\":" + MaDonHang + ",\"trangThai\":\"" + TrangThai + "\"}");
            } catch (Exception Loi) {
                GuiJson(TraoDoi, 500, "{\"loi\":\"" + Loi.getMessage().replace("\"", "'") + "\"}");
            }
        });
        MayChu.createContext("/api/tusach", TraoDoi -> {
            String ThamSo = TraoDoi.getRequestURI().getQuery();
            int MaKH = Integer.parseInt(ThamSo.split("=")[1]);
            StringBuilder ChuoiJson = new StringBuilder("[");
            try (Connection KetNoi = KetNoiSQL.LayKetNoi();
                 PreparedStatement CauLenh = KetNoi.prepareStatement(
                     "SELECT s.tenSach, s.dinhDang FROM TuSachDienTu t " +
                     "JOIN Sach s ON t.maSach = s.maSach WHERE t.maKH=?")) {
                CauLenh.setInt(1, MaKH);
                ResultSet KetQua = CauLenh.executeQuery();
                boolean LaPhanTuDau = true;
                while (KetQua.next()) {
                    if (!LaPhanTuDau) ChuoiJson.append(",");
                    LaPhanTuDau = false;
                    ChuoiJson.append(String.format("{\"tenSach\":\"%s\",\"dinhDang\":\"%s\"}",
                        KetQua.getString("tenSach"), KetQua.getString("dinhDang")));
                }
            } catch (Exception Loi) {}
            ChuoiJson.append("]");
            GuiJson(TraoDoi, 200, ChuoiJson.toString());
        });
        MayChu.createContext("/api/admin/duyet", TraoDoi -> {
            Map<String, String> DuLieu = TachDuLieuForm(DocNoiDungGuiLen(TraoDoi));
            try (Connection KetNoi = KetNoiSQL.LayKetNoi()) {
                PreparedStatement LenhKiemTra = KetNoi.prepareStatement(
                    "SELECT hoTen FROM Admin WHERE tenDangNhap=? AND matKhau=?");
                LenhKiemTra.setString(1, DuLieu.get("taiKhoan"));
                LenhKiemTra.setString(2, DuLieu.get("matKhau"));
                if (!LenhKiemTra.executeQuery().next()) {
                    GuiJson(TraoDoi, 401, "{\"loi\":\"Sai tài khoản hoặc mật khẩu Admin!\"}");
                    return;
                }
                int MaDonHang = Integer.parseInt(DuLieu.get("maDonHang"));
                PreparedStatement LenhTruKho = KetNoi.prepareStatement(
                    "UPDATE s SET s.soLuongKho = s.soLuongKho - ct.soLuong " +
                    "FROM Sach s JOIN ChiTietDonHang ct ON s.maSach = ct.maSach " +
                    "WHERE ct.maDonHang=? AND s.loaiSach='VAT_LY' AND s.soLuongKho >= ct.soLuong");
                LenhTruKho.setInt(1, MaDonHang);
                LenhTruKho.executeUpdate();
                PreparedStatement LenhCapNhat = KetNoi.prepareStatement(
                    "UPDATE DonHang SET trangThai='DA_XAC_NHAN_DANG_GIAO' WHERE maDonHang=?");
                LenhCapNhat.setInt(1, MaDonHang);
                LenhCapNhat.executeUpdate();
                GuiJson(TraoDoi, 200, "{\"thongBao\":\"Đã duyệt đơn #" + MaDonHang + " và trừ tồn kho!\"}");
            } catch (Exception Loi) {
                GuiJson(TraoDoi, 500, "{\"loi\":\"" + Loi.getMessage().replace("\"", "'") + "\"}");
            }
        });
        MayChu.start();
    }
    private static void GuiJson(HttpExchange TraoDoi, int MaTrangThai, String ChuoiJson) throws IOException {
        byte[] DuLieu = ChuoiJson.getBytes(StandardCharsets.UTF_8);
        TraoDoi.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        TraoDoi.sendResponseHeaders(MaTrangThai, DuLieu.length);
        try (OutputStream LuongRa = TraoDoi.getResponseBody()) { LuongRa.write(DuLieu); }
    }
    private static String DocNoiDungGuiLen(HttpExchange TraoDoi) throws IOException {
        return new String(TraoDoi.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    }
    private static Map<String, String> TachDuLieuForm(String NoiDung) {
        Map<String, String> BanDo = new HashMap<>();
        for (String Cap : NoiDung.split("&")) {
            String[] Mang = Cap.split("=", 2);
            if (Mang.length == 2) {
                BanDo.put(URLDecoder.decode(Mang[0], StandardCharsets.UTF_8),
                          URLDecoder.decode(Mang[1], StandardCharsets.UTF_8));
            }
        }
        return BanDo;
    }
}
