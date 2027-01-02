# Gọi demo tự động với ZEGOCLOUD

Bản debug có thể tự lấy và làm mới token theo tài khoản Firebase đang đăng nhập. Token có thời hạn một giờ; app lên lịch lấy token mới trước khi hết hạn và cũng xử lý tín hiệu sắp hết hạn từ SDK. Bạn không cần tạo hoặc dán token cho từng tài khoản trong mỗi buổi demo.

Đây là công cụ **dành cho demo cục bộ**. Cần bật dịch vụ trên máy tính trong lúc demo; bản release không có phần kết nối tự động này. Chưa xác nhận cuộc gọi thật cho đến khi kiểm thử với project ZEGOCLOUD và hai thiết bị của nhóm.

## 1. Chuẩn bị một lần

1. Trong [ZEGOCLOUD Console](https://console.zegocloud.com/), tạo hoặc chọn project và lấy **App ID** cùng **Server Secret**. Server Secret là chuỗi 32 byte; đây không phải token tạm. Không gửi Server Secret qua chat và không đưa vào source, APK hay Git. [Tài liệu ZEGOCLOUD về token](https://www.zegocloud.com/docs/uikit/callkit-android/advanced-features/use-tokens-for-authentication).
2. Đặt `app/google-services.json` của Firebase nhóm vào đúng thư mục, bật Authentication và có hai tài khoản để thử.
3. Cài Node.js 18 trở lên và Android SDK Platform-Tools. Kết nối hai thiết bị qua USB debugging hoặc ADB không dây đã ghép nối; chấp nhận hộp thoại cấp quyền debug trên từng máy. Máy ảo Android cũng có thể dùng ADB.
4. Trên máy tính và thiết bị cần có Internet, đồng hồ nên đặt tự động. Máy tính cần kết nối tới máy chủ xác thực Firebase; hai thiết bị cần kết nối tới dịch vụ ZEGOCLOUD.
5. Cài **bản debug mới nhất** lên từng thiết bị bằng nút Run trong Android Studio hoặc, khi ADB đã nhận thiết bị:

   ```powershell
   .\gradlew.bat :app:assembleDebug :app:installDebug --no-configuration-cache
   ```

   `assembleDebug` riêng chỉ tạo APK, không tự cài lên điện thoại.

## 2. Chạy trước mỗi buổi demo

Mở PowerShell tại thư mục gốc project:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\start-demo-calls.ps1
```

Lần đầu script yêu cầu App ID, danh sách Firebase UID tùy chọn và Server Secret. Nhập Server Secret ngay trong terminal: ký tự sẽ được ẩn. Nếu để danh sách UID trống, mọi tài khoản Firebase hợp lệ của project đang đăng nhập trên **thiết bị đã ghép nối** có thể dùng dịch vụ. Muốn giới hạn tài khoản, nhập các UID cách nhau bằng dấu phẩy; UID hiển thị tại **Profile → Configure test calls** trên bản debug.

Script lưu Server Secret và khóa ghép nối dưới dạng được Windows mã hóa theo tài khoản và máy hiện tại trong `.gradle-user/demo-calls/`. Thư mục này đã được Git bỏ qua. Script tự cài dependency Node lần đầu nếu còn thiếu, tạo ADB reverse và ghép các thiết bị đã cài app debug. Sau đó giữ cửa sổ PowerShell mở; bấm **Ctrl+C** khi demo xong.

Trên mỗi thiết bị, mở Chatly và đăng nhập. App sẽ tự xin token; nếu vừa khởi động dịch vụ, chờ vài giây rồi thử nút gọi. Lần đầu có thể cần chờ tối đa khoảng 20 giây để app thử lại. Dùng hai tài khoản, cùng project ZEGOCLOUD và cấp quyền micro/camera. Giữ cả hai app đang mở để kiểm thử lời mời trực tuyến.

Nếu cắm thêm thiết bị hoặc cài lại APK sau khi dịch vụ đã chạy, mở một PowerShell khác tại thư mục project và ghép lại:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\start-demo-calls.ps1 -PairOnly
```

Nếu đổi App ID, Server Secret hoặc danh sách UID, dừng dịch vụ, chạy lại script với `-Configure`, sau đó ghép lại các thiết bị. Những thiết bị không kết nối lúc cấu hình cần chạy `-PairOnly` khi kết nối trở lại.

## Cách hoạt động và phạm vi

- Dịch vụ chỉ lắng nghe `127.0.0.1:8765` trên máy tính. ADB reverse nối cổng cục bộ của thiết bị tới máy tính; script không mở cổng ra mạng LAN.
- Một khóa ghép nối được tạo khi thiết lập và ghi vào vùng dữ liệu **không sao lưu** của app debug thông qua `adb run-as`. Trao đổi token giữa app và dịch vụ được mã hóa; dịch vụ xác minh chữ ký Firebase ID token rồi tạo token ZEGOCLOUD cho chính UID đó. Server Secret không được gửi tới thiết bị.
- Khi app đăng nhập hoặc khôi phục phiên, app tự khởi tạo dịch vụ gọi. Trước khi token hết hạn, app yêu cầu token mới và gọi SDK để gia hạn. Nếu dịch vụ chưa chạy, app sẽ thử lại; hãy bật script rồi chờ hoặc bấm gọi lại.
- Kết quả khởi tạo SDK chưa khẳng định token đã được ZEGOCLOUD chấp nhận hoặc cuộc gọi đã kết nối. Tính năng nhận cuộc gọi khi app đóng và backend cấp token cho bản phát hành vẫn cần triển khai riêng.
- Mục **Profile → Configure test calls** vẫn có thể dùng nhập token thủ công như phương án dự phòng. Nếu đã cấu hình thủ công trong phiên hiện tại, app không tự ghi đè cấu hình đó.

## Xử lý lỗi thường gặp

| Hiện tượng | Cách kiểm tra |
| --- | --- |
| Script báo không có thiết bị | Bật USB debugging, chấp nhận quyền ADB, chạy `adb devices`; cài bản debug rồi chạy script với `-PairOnly`. |
| App vẫn báo dịch vụ gọi chưa sẵn sàng | Kiểm tra terminal dịch vụ còn mở, thiết bị đã được script ghép nối, đã đăng nhập Firebase, máy tính có Internet; chờ 20 giây hoặc bấm gọi lại. |
| Script báo cổng 8765 đang dùng | Dừng dịch vụ demo cũ hoặc giải phóng cổng đang xung đột; script không tự dừng tiến trình khác. |
| Bấm gọi nhưng không kết nối | Kiểm tra App ID và Server Secret thuộc cùng project ZEGOCLOUD, hai tài khoản đã đăng nhập, quyền micro/camera và kết nối Internet. Cần kiểm thử hai thiết bị thực tế để xác định lỗi SDK hoặc cấu hình dịch vụ. |
| Tài khoản mới không lấy được token khi có danh sách UID | Dừng dịch vụ và chạy `-Configure` để bổ sung UID, hoặc để trống danh sách UID khi dùng các thiết bị demo đã ghép nối. |
| Mở app trên máy tính khác | Thiết lập lại một lần trên máy đó; file bí mật được Windows mã hóa theo máy và tài khoản đã tạo. |

Kiểm thử tự động cho dịch vụ cục bộ:

```powershell
npm.cmd ci --prefix scripts/zego-demo-server
npm.cmd test --prefix scripts/zego-demo-server
```
