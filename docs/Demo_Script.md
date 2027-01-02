# Kịch bản demo Chatly

Cập nhật ngày 14/12/2026. Thời lượng gợi ý: 12–18 phút. Đây là kịch bản thao tác và lời dẫn cho bản debug, không phải kết quả nghiệm thu: các luồng Firebase và multimedia vẫn cần nhóm tự chạy trên các thiết bị với cấu hình của nhóm.

## 1. Chuẩn bị trước buổi demo

- Hai thiết bị Android 8 trở lên, A và B, có mạng, loa và micro; dùng camera và GPS thật nếu trình diễn các mục tương ứng. Chuẩn bị thêm thiết bị và tài khoản C nếu demo nhóm ba người. Cài cùng bản debug APK trên các thiết bị.
- Hai tài khoản Firebase A và B khác nhau, đã xác thực email, có tên dễ nhận biết. Chuẩn bị thêm một địa chỉ email chưa đăng ký nếu muốn trình diễn đăng ký và xác thực tại chỗ. Không dùng dữ liệu riêng tư thật.
- Trong Firebase của nhóm, bật Email/Password, Firestore và Storage; nếu demo đăng nhập Google, bật Google và khai báo SHA-1 của debug keystore, rồi tải lại `app/google-services.json`. Tệp phải có client Android `com.group12.chatly`; giữ cấu hình theo quy định của nhóm.
- Rà soát rules và index đang dùng trên **dự án Firebase demo**. `firestore.rules`, `storage.rules`, `firestore.indexes.json` trong repo là thay đổi ở source, chưa được tự động triển khai. Storage Rules mới truy vấn Firestore để kiểm tra thành viên và có thể cần cấp quyền cross-service khi cấu hình. Xem xét tương thích dữ liệu cũ và tác động trước khi triển khai; không coi kết quả emulator là bằng chứng production đã an toàn.
- Trên A chuẩn bị ảnh, video ngắn và một tệp nhỏ hơn 50 MB. Trên B cài ứng dụng mở tệp và ứng dụng bản đồ. Kiểm tra cài đặt cho phép micro/camera/vị trí theo nội dung demo.
- Nếu có demo cuộc gọi: thiết lập một lần App ID và Server Secret trên máy tính rồi chạy [dịch vụ token demo tự động](Demo_Calls.md). Bản debug sẽ tự xin và làm mới token cho từng tài khoản đã đăng nhập; giữ terminal dịch vụ và hai ứng dụng đang mở. Không đưa Server Secret vào app hoặc Git. Tính năng vẫn cần được thử bằng project và thiết bị thật.
- Vị trí hiện có thể mở bằng ứng dụng bản đồ ngoài. Maps API key trong source là placeholder, vì vậy không cam kết bản đồ nhúng chạy trước khi nhóm cấu hình và kiểm thử.
- Chuẩn bị sẵn ảnh/video chụp màn hình từ **chính lần chạy thành công của nhóm** để dùng khi mạng không ổn định; đánh dấu đó là bản ghi, không giả làm demo trực tiếp.

Chạy từ PowerShell ở thư mục gốc:

```powershell
.\scripts\demo-check.ps1
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-configuration-cache
```

Nếu PowerShell chặn script cục bộ, có thể chạy một lần bằng `powershell -ExecutionPolicy Bypass -File .\scripts\demo-check.ps1`. Script chỉ kiểm tra file cục bộ, không xác minh quyền Firebase, tài khoản, token gọi hay thiết bị. APK nằm tại `app/build/outputs/apk/debug/app-debug.apk`.

## 2. Lời mở đầu (30 giây)

**Nói:** “Chatly là ứng dụng Android nhắn tin và trao đổi nội dung đa phương tiện. Nhóm sẽ minh họa hai tài khoản A và B, từ kết bạn đến gửi tin, ảnh, video, tệp, thoại và vị trí.”

**Thao tác:** Giới thiệu hai màn hình và tên của A, B. Nói rõ mục nào đang dùng bản ghi hoặc bị bỏ qua vì thiếu cấu hình.

## 3. Tài khoản và hồ sơ (1–2 phút)

**Nói:** “Người dùng có thể tạo tài khoản bằng email và hoàn tất xác thực trước khi sử dụng.”

1. Nếu trình diễn trực tiếp, chọn đăng ký, nhập tên, email mới và mật khẩu hợp lệ; đồng ý điều khoản. Mở email xác thực, bấm liên kết, quay lại ứng dụng và kiểm tra xác thực. Sau đó hoàn tất hồ sơ nếu được yêu cầu.
2. Đăng nhập A và B trên hai máy. Với Google Sign-In chỉ thao tác nếu đã kiểm tra SHA-1, web OAuth client và Google Play Services trước buổi trình bày.
3. Trên A, mở **Profile**, vào sửa hồ sơ hoặc đổi ảnh đại diện; quay lại kiểm tra tên/ảnh hiển thị.

**Cần quan sát:** Vào được màn chính và hồ sơ; không công bố thông tin đăng nhập. Khi email xác thực đến chậm, dùng hai tài khoản đã chuẩn bị và giải thích phần đăng ký phụ thuộc email/Firebase.

## 4. Tìm và kết bạn (1–2 phút)

**Nói:** “A tìm B và gửi lời mời; B có thể chấp nhận hoặc từ chối trước khi hai người xuất hiện trong danh bạ.”

1. A mở **Contacts**, chọn **add a friend** hoặc **add your first friend**, chọn tìm bạn, tìm B, chọn **Send request**.
2. Trên B, mở **Contacts → Friend requests**, chọn lời mời của A và **Accept**. Có thể dùng tài khoản thử nghiệm khác để minh họa **Decline**.
3. Kiểm tra A và B xuất hiện trong danh bạ của nhau, sau đó A chọn B để mở chat.

**Cần quan sát:** B chỉ xuất hiện trong danh sách bạn sau khi lời mời được chấp nhận. Nếu đã là bạn từ trước, chuẩn bị cặp tài khoản khác hoặc dùng tính năng xóa bạn trên tài khoản thử nghiệm trước buổi demo.

## 5. Tin nhắn và tương tác (2 phút)

**Nói:** “Hai người nhắn tin thời gian thực. Người dùng có thể phản hồi, thả biểu cảm và thu hồi tin của mình.”

1. A gửi “Chào B, đây là bản demo Chatly”. Quan sát tin xuất hiện trên B; B trả lời bằng một tin khác.
2. Nhấn giữ một tin để mở menu, chọn biểu cảm. Quan sát ở máy còn lại.
3. B nhấn giữ tin của A, chọn **Reply**, nhập câu trả lời và gửi; kiểm tra phần tham chiếu tin gốc trên cả hai màn hình.
4. A nhấn giữ **tin do A gửi**, chọn **Delete** để thu hồi. Kiểm tra thông báo tin đã thu hồi và phần trả lời không còn trích nguyên nội dung bị thu hồi.

**Cần quan sát:** Tin đi/đến, phản ứng và tham chiếu cập nhật. Chỉ giới thiệu thông báo đã đọc/đang gõ nếu đã thấy chúng hoạt động đúng khi tập dượt; nhãn online chưa là bằng chứng presence chính xác.

## 6. Chat nhóm cơ bản (1–2 phút)

**Nói:** “A có thể tạo một cuộc trò chuyện với nhiều thành viên và gửi tin hoặc nội dung đa phương tiện trong nhóm.”

1. Trên A, mở danh sách **Chats**, chọn tạo cuộc trò chuyện mới, bấm **Create a group**.
2. Chọn B và C, bấm **Create a group**, nhập tên nhóm và xác nhận. Nhóm hỗ trợ 3–30 người, tính cả người tạo.
3. A gửi một tin chữ, sau đó gửi ảnh nếu đủ thời gian. B và C mở nhóm từ danh sách chat hoặc bộ lọc **groups**, kiểm tra tên người gửi và nội dung. B trả lời để A và C quan sát.

**Cần quan sát:** Ba thành viên nhìn thấy cùng hội thoại, tin gửi đúng nhóm và người ngoài không được cấp quyền đọc theo rules đã được triển khai cho dự án demo. Thành viên hiện cố định lúc tạo; chưa trình diễn thêm/xóa/rời nhóm, đổi tên hoặc cuộc gọi nhóm.

## 7. Ảnh, video, camera và tệp (2–3 phút)

**Nói:** “Ngoài tin chữ, Chatly cho phép gửi nội dung từ thư viện, chụp ảnh và chia sẻ tài liệu.”

1. A bấm biểu tượng đính kèm → **Gallery**, chọn ảnh; đợi gửi xong. B bấm ảnh để xem.
2. Lặp lại với video ngắn; B mở và phát. Dùng video đủ nhỏ và chờ hoàn tất upload.
3. Chọn **Camera**, cấp quyền nếu được hỏi, chụp và xác nhận; B mở ảnh.
4. Chọn **File**, gửi tệp đã chuẩn bị; B mở tệp bằng ứng dụng tương ứng.

**Cần quan sát:** Mỗi nội dung hiển thị ở máy B và mở được. Nếu upload lỗi, trình bày thông báo và **Retry**; không khẳng định tệp đã gửi trước khi B nhìn thấy. Giới hạn hiện tại là dưới 50 MB; retry chỉ có khi màn hình còn mở.

## 8. Ghi âm và chia sẻ vị trí (1–2 phút)

**Nói:** “Ứng dụng hỗ trợ gửi lời nhắn bằng giọng nói và chỉ chia sẻ vị trí sau khi người dùng xác nhận.”

1. A bấm micro hoặc chọn **Voice**, cấp quyền micro, nói ít nhất một giây, bấm gửi. B phát tin thoại và kiểm tra âm thanh. Có thể bắt đầu bản ghi khác rồi hủy để minh họa.
2. A chọn **Location**, cấp quyền vị trí và bật GPS nếu được yêu cầu. Đọc hộp thoại tọa độ/độ chính xác, bấm chia sẻ. B bấm tin vị trí và mở bằng ứng dụng bản đồ.

**Cần quan sát:** Âm thanh nghe được; vị trí chỉ được gửi sau xác nhận. Nếu GPS hoặc quyền bị tắt, trình diễn thông báo và nêu đây là trường hợp lỗi; không chia sẻ vị trí nhạy cảm.

## 9. Gọi thoại/video – tùy chọn (1–2 phút)

**Nói:** “Với cấu hình dịch vụ gọi thử nghiệm, A có thể gửi lời mời thoại hoặc video tới B.”

1. Đảm bảo dịch vụ token demo đang chạy, cả hai thiết bị đã ghép nối ADB, đăng nhập tài khoản riêng, có mạng và đang mở app.
2. A bấm nút gọi thoại trong chat; B nhận và chấp nhận. Nói thử, sau đó kết thúc.
3. Nếu cuộc gọi thoại đã chạy ổn định và có đủ thời gian, lặp lại bằng nút video; cấp quyền camera và micro.

**Cần quan sát:** B thấy lời mời; hai phía thực sự nghe/nhìn thấy nhau. Nếu không có token hoặc chưa chạy thành công, bỏ qua demo trực tiếp và báo tính năng đang chờ kiểm thử. Chưa có cơ chế cấp/refresh token trên server hoặc đảm bảo lời mời khi app đóng.

## 10. Quyền truy cập và kết thúc (1 phút)

**Nói:** “Nhóm đã xây dựng Rules theo thành viên hội thoại và có bài kiểm thử bằng Firebase Emulator. Rules phải được rà soát và áp dụng riêng trên dự án demo trước khi dùng thực tế.”

Nếu muốn minh họa kết quả tự động, chuẩn bị trước Node.js, Java và dependency rồi chạy:

```powershell
npm.cmd ci --prefix tests/firebase-rules
npm.cmd test --prefix tests/firebase-rules
```

Bài kiểm thử dùng project giả `demo-chatly`, chỉ chạy khi cả Firestore và Storage Emulator hoạt động; nó không thay đổi rules của Firebase thật. Các URL tải tệp có token là liên kết có thể được chia sẻ; việc thu hồi tin chưa xóa tệp hoặc thu hồi URL đã cấp.

**Nói kết thúc:** “Các luồng đã có trong source và build được; kết quả sử dụng hai thiết bị, các trường hợp lỗi và cuộc gọi sẽ được ghi nhận sau khi nhóm kiểm thử với cấu hình thật.”

## 11. Bảng ghi nhận khi tập dượt

| Nội dung | Kết quả | Bằng chứng hoặc lỗi cần sửa |
| --- | --- | --- |
| Đăng ký/xác thực, đăng nhập, sửa hồ sơ | Chưa kiểm thử | |
| Kết bạn, chấp nhận/từ chối | Chưa kiểm thử | |
| Chat chữ, reply, reaction, thu hồi | Chưa kiểm thử | |
| Tạo nhóm, gửi/nhận tin và ảnh trên ba tài khoản | Chưa kiểm thử | |
| Ảnh, video, camera, tệp | Chưa kiểm thử | |
| Voice, vị trí, từ chối quyền | Chưa kiểm thử | |
| Gọi thoại và video nếu đủ token | Chưa kiểm thử | |
| Mất mạng, xoay màn hình, Android khác phiên bản | Chưa kiểm thử | |

Quản lý thành viên nhóm, gửi FCM từ backend, presence đáng tin cậy, cơ chế token cuộc gọi cho production và tải lên bền vững khi app đóng chưa hoàn thiện; không đưa vào danh sách chức năng đã nghiệm thu.
