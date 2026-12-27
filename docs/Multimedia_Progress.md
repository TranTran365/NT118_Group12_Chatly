# Tiến độ multimedia – 05/12/2026

Tài liệu này phản ánh source trong workspace, gồm các thay đổi đang phát triển. “Đã triển khai” nghĩa là có luồng trong code; chưa đồng nghĩa đã nghiệm thu trên thiết bị hoặc trên Firebase thật.

> Cập nhật kiểm thử 07/12/2026: debug APK build thành công và 41/41 unit test pass; workspace vẫn thiếu `app/google-services.json` và chưa kiểm thử Firebase/thiết bị thật.

## Đã triển khai trong source

| Hạng mục | Kết quả hiện có |
| --- | --- |
| Ảnh và video | Chọn tối đa 10 ảnh/video; ảnh được nén trên luồng nền, sau đó upload lên Firebase Storage và gửi tin nhắn. Có màn hình xem ảnh và phát video. |
| Camera và tệp | Chụp ảnh qua ứng dụng camera hệ thống hoặc chọn tài liệu qua trình chọn tệp; upload và gửi trong chat. Tệp mở bằng ứng dụng bên ngoài. |
| Tin nhắn thoại | Bấm micro để bắt đầu ghi AAC/M4A, chọn gửi hoặc hủy; giới hạn 1–120 giây, upload rồi gửi tin nhắn. Có phát/dừng tiếp tục trong chat; rời màn hình sẽ dừng phát hoặc hủy ghi. |
| Vị trí | Xin quyền vị trí chính xác hoặc gần đúng; hiển thị tọa độ và độ chính xác để người dùng xác nhận trước khi gửi. Tin nhắn mở bản đồ ngoài nếu chưa cấu hình Maps API key. Vị trí gần nhất chỉ được dùng nếu không quá 5 phút. |
| Xử lý lỗi và cache | Có thông báo lỗi và lựa chọn thử lại upload/gửi khi màn hình còn mở; giới hạn upload dưới 50 MB; dọn tệp tạm multimedia cũ. Đã sửa điều kiện đọc trong `storage.rules` và ngăn khởi tạo Zego với cấu hình mẫu. |

Các nút gọi trong chat hiện thông báo chưa cấu hình; UI cuộc gọi và helper Zego có sẵn nhưng chưa chứng minh được một cuộc gọi thật. Giao diện ghi âm hiện là bấm để ghi rồi bấm gửi/hủy; thao tác giữ, vuốt, khóa và tạm dừng chưa được kết nối.

## Nhiệm vụ tiếp theo

1. Cấu hình `app/google-services.json` cho dự án Firebase của nhóm, sau đó build lại và chạy ứng dụng; tệp này không có trong workspace hiện tại.
2. Rà soát và triển khai Firestore/Storage Rules trên Firebase, sau đó kiểm thử upload và đọc bằng hai tài khoản. **Rules hiện tại chưa giới hạn theo thành viên hội thoại**; download URL cũng là liên kết có token, cần được xử lý như dữ liệu nhạy cảm. Không sử dụng cấu hình hiện tại cho dữ liệu riêng tư thực tế.
3. Kiểm thử hai thiết bị: gửi/nhận ảnh, video, tài liệu và voice; giới hạn kích thước; camera không khả dụng; hủy/từ chối quyền; vị trí gần đúng, GPS tắt; xoay màn hình; mất mạng và thử lại. Kiểm tra tương thích Android và dọn tệp tạm.
4. Hoàn thiện trạng thái upload theo từng tệp, khôi phục sau khi ứng dụng bị đóng và cơ chế dọn object không còn message nếu ghi Firestore thất bại. Hiện retry chỉ khả dụng khi màn hình tương ứng còn mở; không có hàng đợi gửi bền vững.
5. Cấu hình Google Maps API key nếu muốn xem bản đồ ngay trong ứng dụng. Cấu hình ZegoCloud theo phương án bảo vệ credential phù hợp, nối lifecycle đăng nhập/đăng xuất và luồng gọi trong chat, rồi kiểm thử cuộc gọi đi/đến trên hai thiết bị.
6. Bổ sung kiểm thử tự động cho permission, ghi/phát audio, upload, xử lý lỗi và các luồng giao diện; cải thiện thao tác ghi âm và tiến độ phát nếu nhóm cần các tính năng đó.

## Kiểm chứng của đợt này

- Đã chạy độc lập **6 unit test** cho model tin nhắn, phân loại/tên tệp và kiểm tra cấu hình Zego bằng JUnit. Hai kiểu Firebase `Timestamp` và `ServerTimestamp` được thay bằng stub tối thiểu cho bài test model; đây không phải kiểm thử Firebase.
- Đã phân tích cú pháp các tệp Java thay đổi bằng trình biên dịch JDK; bước này không kiểm tra liên kết dependency hay hành vi Android.
- Đã biên dịch riêng tài nguyên Android bằng AAPT2 sau khi sửa hai comment XML sai cú pháp trong tài nguyên hồ sơ; chưa thực hiện bước liên kết tài nguyên với toàn bộ dependency.
- Ngày 07/12, `:app:assembleDebug :app:testDebugUnitTest` đã thành công với **41/41 test pass**. Chưa thử Firebase hoặc thiết bị thật vì workspace chưa có cấu hình Firebase.

## Nội dung báo cáo ngắn

**Công việc đã triển khai:** Tích hợp các luồng ảnh/video, chụp ảnh, tệp, tin nhắn thoại và chia sẻ vị trí vào màn hình chat; bổ sung xử lý quyền, nén ảnh, upload, phát/xem và xử lý lỗi cơ bản.

**Nhiệm vụ tiếp theo:** Cấu hình Firebase và kiểm thử hai thiết bị; củng cố quyền truy cập dữ liệu, xử lý upload sau khi ứng dụng bị đóng; cấu hình và hoàn thiện cuộc gọi ZegoCloud. Các hạng mục multimedia đang ở trạng thái đã triển khai trong code, chờ build và nghiệm thu thực tế.
