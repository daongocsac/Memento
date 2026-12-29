# MEMENTO — Sổ Nhật Ký Cá Nhân

**MEMENTO** là ứng dụng sổ nhật ký và ghi chép cá nhân dành riêng cho người Việt — hoạt động **hoàn toàn ngoại tuyến (100% offline)**, không cần tài khoản, không gửi dữ liệu lên máy chủ, giúp bạn lưu giữ trọn vẹn mọi kỷ niệm một cách riêng tư và bền lâu.

## Điểm nổi bật

- **Không gian viết & đọc tinh tế**: Kết hợp bộ font **Be Vietnam Pro** và **Lora** đầy đủ dấu tiếng Việt với các nét Thường / Đậm / Nghiêng rõ nét; hỗ trợ chế độ tập trung viết, xem trước trang đọc và 3 nền giấy (*Sáng*, *Giấy kem*, *Tối*).
- **Trình bày bài viết linh hoạt**: Chữ đậm, nghiêng, tiêu đề mục, trích dẫn, gạch đầu dòng, dấu ngắt đoạn hoa văn, **tô màu chữ** trực quan và **chèn ảnh xen giữa các đoạn văn** kèm chú thích.
- **Trình xem ảnh & chia sẻ tiện lợi**: Chạm vào ảnh để xem toàn màn hình (chụm phóng to, kéo di chuyển, chạm đúp). Hỗ trợ chép sẵn nội dung giữ định dạng kèm gửi ảnh để đăng nhanh lên Facebook, hoặc xuất nguyên bài viết thành một ảnh đẹp.
- **Tìm kiếm & Lịch gọn gàng**: Bộ lọc xổ xuống theo *Phạm vi*, *Thời gian* (*Mọi thời gian*, *Tháng này*, *Tùy chọn*) và *Danh mục*, kết quả hiển thị dạng **Mục lục** phân trang tối đa 20 bài/trang; xem lại sự kiện theo lịch tháng và mục *"Ngày này năm xưa"*.
- **Bảo mật & Sao lưu an toàn**: Khóa ứng dụng bằng mã PIN / sinh trắc học, bảo vệ màn hình và sao lưu/phục hồi tệp `.memento` được mã hóa (kèm ảnh đính kèm).

## Thông tin kỹ thuật

- **Nền tảng**: Android (Kotlin, Jetpack Compose, Material 3)
- **Lưu trữ cục bộ**: Room Database & DataStore (không sử dụng đám mây)
- **Phiên bản**: `1.1.0` (`minSdk 24` / Android 7.0+, `targetSdk 36`)

## Tạo file APK trên GitHub

Dự án đã tích hợp sẵn workflow tại `.github/workflows/build-apk.yml`:

1. Đồng bộ mã nguồn lên GitHub.
2. Vào tab **Actions → Build APK** (hoặc bấm **Run workflow** khi muốn chạy thủ công).
3. Khi lượt chạy hiện dấu tích xanh ✅, mở mục **Artifacts** và tải **`Memento-APK`** về giải nén lấy `app-debug.apk`.
