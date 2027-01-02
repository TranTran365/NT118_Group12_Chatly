# Tiến độ Chatly và multimedia – 14/12/2026

“Đã triển khai” dưới đây có nghĩa là đã có luồng tương ứng trong source. Việc build và test cục bộ không chứng minh luồng đó chạy đúng trên Firebase thật hoặc trên hai thiết bị.

## Đã triển khai trong source

| Hạng mục | Kết quả hiện có |
| --- | --- |
| Chat 1-1 | Gửi/nhận tin, trạng thái đọc/đang gõ, reaction và thu hồi. Tin trả lời tham chiếu ID tin gốc; khi thu hồi xóa nội dung, metadata và bản xem trước tin cuối nếu trùng. |
| Chat nhóm cơ bản | Tạo nhóm 3–30 người, hiện danh sách nhóm và gửi tin/nội dung multimedia cho các thành viên. Thành viên được cố định lúc tạo; chưa có quản lý nhóm hoặc gọi nhóm. |
| Kết bạn | Tìm người dùng, gửi lời mời, xem danh sách lời mời đến, chấp nhận/từ chối và hiển thị bạn đã chấp nhận. |
| Ảnh và video | Chọn tối đa 10 ảnh/video; nén ảnh trên luồng nền, upload Storage, gửi tin; có màn xem ảnh/phát video. |
| Camera và tệp | Chụp ảnh qua camera hệ thống hoặc chọn tài liệu; upload và gửi trong chat. Tệp mở bằng ứng dụng bên ngoài. |
| Tin nhắn thoại | Bấm micro để ghi AAC/M4A, gửi hoặc hủy; thời lượng 1–120 giây. Có phát/dừng tiếp tục; rời màn hình sẽ dừng phát hoặc hủy ghi. |
| Vị trí | Xin quyền, hiển thị tọa độ và độ chính xác để xác nhận trước khi gửi; có thể mở bản đồ ngoài. Vị trí gần nhất chỉ được dùng nếu không quá 5 phút. |
| Gọi thử | Nối lời mời thoại/video ZEGOCLOUD và quyền camera/micro. Bản debug có dịch vụ cục bộ tự cấp/gia hạn token theo tài khoản đã đăng nhập; cần cấu hình và kiểm thử cuộc gọi thật. Chưa có backend production hoặc nhận cuộc gọi khi app đóng. |
| Quyền dữ liệu | Có Firestore/Storage Rules theo thành viên và index cần cho danh sách chat trong source; có bài test emulator. Các file này **chưa được triển khai tự động lên Firebase của nhóm**. |
| Lỗi và cache | Giới hạn upload dưới 50 MB, có thông báo lỗi và retry upload/gửi khi màn hình còn mở, có dọn một số tệp multimedia tạm cũ. |

## Đã kiểm chứng

- Debug APK và release APK build thành công; 51/51 unit test Android pass với cấu hình Firebase cục bộ.
- Dịch vụ token demo: 5/5 bài kiểm thử Node pass. Máy ảo Android đã ghép nối ADB và trao đổi mã hóa với dịch vụ giả; kiểm thử Firebase Auth Emulator xác nhận app tự khởi tạo, yêu cầu token mới và dọn phiên khi đăng xuất. Các bài này dùng khóa/tài khoản giả, chưa xác nhận dịch vụ ZEGOCLOUD thật.
- Firestore và Storage Emulator: 8/8 bài test Rules pass, gồm quyền hội thoại 1-1/nhóm, tin và tệp, thu hồi, lời mời kết bạn, avatar và truy cập chưa đăng nhập. Emulator không thay đổi Firebase thật và không chứng minh rules đang chạy trên đó.
- Cài APK debug trên máy ảo Android mới tạo, mở từ Splash tới Welcome và Register; bấm đăng ký khi bỏ trống dữ liệu hiển thị lỗi tên, email và mật khẩu. Chưa đăng nhập hoặc gửi dữ liệu Firebase từ máy ảo.
- Script `scripts/demo-check.ps1` được chạy thành công trong workspace hiện tại: phát hiện cấu hình Android client và web OAuth client; Maps key vẫn là placeholder. Script không xác thực dịch vụ hay thông tin đăng nhập.
- Chưa kiểm thử trên hai thiết bị với hai tài khoản, chưa xác nhận các luồng multimedia hoặc một cuộc gọi thật.

## Nhiệm vụ tiếp theo

1. Tập dượt [kịch bản demo](Demo_Script.md) với hai tài khoản, hai thiết bị và Firebase của nhóm; thêm tài khoản/thiết bị thứ ba để thử nhóm: chat/reply/thu hồi, kết bạn, ảnh/video/camera/tệp/voice/vị trí, từ chối quyền, mất mạng và xoay màn hình. Ghi rõ lỗi và kết quả thực tế vào bảng trong kịch bản.
2. So sánh rules mới với dữ liệu, phiên bản app và quy tắc đang chạy, rà soát rồi triển khai có kiểm soát lên dự án demo. Thiết lập Storage–Firestore cross-service nếu được yêu cầu, triển khai index và kiểm thử với tài khoản trong/ngoài hội thoại. Rules chỉ bảo vệ những yêu cầu đi qua SDK; download URL có token là liên kết có thể chia sẻ. Thu hồi tin chưa xóa object hoặc thu hồi URL đã cấp và hiện yêu cầu kết nối mạng.
3. Tách dữ liệu nhạy cảm như email, số điện thoại và FCM token khỏi hồ sơ mà mọi tài khoản đã đăng nhập có thể đọc; kiểm tra quyền và quy trình di chuyển dữ liệu. Chưa nên dùng cấu hình hiện tại cho dữ liệu riêng tư thực tế.
4. Thiết lập [cấp token tự động cho demo](Demo_Calls.md) và kiểm thử cuộc gọi trên hai thiết bị. Trước phát hành cần backend cấp/gia hạn token an toàn, xử lý lời mời khi app đóng và các tình huống token hết hạn. Không nhúng server secret vào APK.
5. Hoàn thiện quản lý thành viên/đổi tên/rời nhóm, backend gửi thông báo FCM, presence đáng tin cậy và những mục UI còn là khung. Kiểm thử đăng nhập Google, email xác thực và khôi phục mật khẩu với tài khoản thử nghiệm.
6. Thêm hàng đợi upload bền vững khi app đóng, dọn object không còn message nếu ghi Firestore thất bại, thêm test UI/permission và kiểm thử release. Cấu hình Maps API key nếu muốn bản đồ nhúng.

## Nội dung báo cáo ngắn

**Đã triển khai:** Tích hợp chat 1-1 và nhóm cơ bản, trả lời, tương tác và kết bạn; nối ảnh/video, camera, tệp, voice và vị trí; bổ sung đường gọi thử bằng token cho bản debug và Rules theo thành viên.

**Đã kiểm chứng:** Build debug/release, 51 unit test Android, 5 bài test dịch vụ token demo, 8 bài test Rules trên emulator và kiểm thử ghép nối/tự gia hạn bằng dữ liệu giả trên máy ảo.

**Cần tiếp tục:** Nghiệm thu đa tài khoản trên Firebase thật; rà soát/triển khai rules và bảo vệ dữ liệu; kiểm thử cuộc gọi; hoàn thiện quản lý nhóm, thông báo và các trường hợp lỗi trước khi coi project là hoàn chỉnh.
