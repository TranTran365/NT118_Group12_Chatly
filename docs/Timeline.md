# **Kế hoạch Phát triển Dự án: Ứng dụng giao tiếp trực tuyến đa phương tiện cho Android**

Tài liệu này chi tiết hóa lộ trình phát triển và phân chia trách nhiệm cho dự án ứng dụng Android sử dụng ngôn ngữ Java, tuân thủ mô hình Incremental Model nhằm đảm bảo tính ổn định và khả năng mở rộng của sản phẩm.

# **1\. Thông tin chung**

* **Tên đề tài:** Ứng dụng giao tiếp trực tuyến đa phương tiện cho Android.  
* **Ngôn ngữ lập trình:** Java (Android SDK).  
* **Nền tảng dịch vụ:** Firebase (BaaS \- Authentication, Firestore, Storage, Cloud Messaging).  
* **Mô hình phát triển:** Incremental Model (Phát triển lũy tiến qua các phân đoạn).

# **2\. Hệ thống tính năng chi tiết**

> **Trạng thái cập nhật 02/11/2026:** Đây là tài liệu kế hoạch. Các mục dưới đây được phân biệt giữa phần đã có trong mã nguồn, phần mới có helper/khung và phần chưa triển khai.

* **Tính năng cốt lõi (Core):**  
  * ✅ Xác thực: Đăng ký, đăng nhập, đăng xuất và lưu/đọc profile Firestore.
  * 🟡 Quản lý tài khoản: Có UI profile và model; cập nhật avatar/upload còn thiếu.
  * ⏳ Danh bạ: Chưa có tìm kiếm/kết bạn end-to-end.
  * ⏳ Chat cơ bản: Chưa có message model, repository, ChatActivity hoặc realtime listener.
* **Tính năng đa phương tiện (Multimedia):**  
  * 🟡 Media Sharing: Có picker, nén ảnh, metadata và viewer; chưa upload/gửi tin nhắn.
  * 🟡 Voice Messaging: Có recorder/player; chưa upload/gắn vào message.
  * 🟡 Vị trí: Có LocationHelper/LocationViewer; chưa chia sẻ trong chat.
* **Tính năng mở rộng (Advanced):**  
  * ⏳ Group Chat: Chưa triển khai.
  * 🟡 Call System: Có Zego helper nhưng chưa có credential thật và UI gọi end-to-end.
  * ⏳ Bảo mật: Chưa có PIN/biometric hoặc mã hóa hội thoại.
  * ⏳ Thông báo: Chưa có FCM service.

# **3\. Phân bổ nhân sự và Trách nhiệm**

| Thành viên | Vai trò chủ chốt | Trách nhiệm chi tiết |
| :---- | :---- | :---- |
| Person | **Backend & Data Lead** | Thiết lập cấu trúc Firebase, thiết kế sơ đồ dữ liệu (Firestore), viết logic Auth, xây dựng DAO/Repository pattern. |
| Person | **UI/UX & Chat Lead** | Thiết kế Layout (XML), quản lý Activity/Fragment, xử lý RecyclerView cho tin nhắn, tối ưu hóa luồng trải nghiệm người dùng. |
| Person | **Multimedia Lead** | Quản lý Permission (Runtime), tích hợp CameraX/MediaRecorder APIs, xử lý tải lên/tải xuống tệp (Firebase Storage), tích hợp Third-party Call SDK. |

# **4\. Timeline chi tiết và phân công**

> **Cập nhật:** 02/11/2026. Tiến độ được đánh giá theo mã nguồn hiện có trên `main`, không chỉ theo kế hoạch ban đầu.

| Tuần / mốc | Thời gian dự kiến | Function / Phân hệ | Hạng mục chi tiết | Phụ trách chính | Phối hợp | Tiến độ | Trạng thái / kết quả hiện tại | Việc tiếp theo |
| :--- | :--- | :--- | :--- | :--- | :--- | :---: | :--- | :--- |
| Tuần 1 | 28/09 - 04/10 | Nền tảng / Firebase | Khởi tạo Android project, Firebase, MVVM, Git Flow | Thành viên 1 | Thành viên 2, 3 | 100% | ✅ Project, Firebase Auth/Firestore, cấu trúc package và rules users đã có | Bổ sung rules cho chats/messages khi có module chat |
| Tuần 1 | 28/09 - 04/10 | UI nền / Navigation | Theme, Splash, Welcome và navigation nền | Thành viên 2 | Thành viên 1 | 100% | ✅ UI nền đã có và build được | Rà soát UI theo luồng nghiệp vụ thực tế |
| Tuần 1 | 28/09 - 04/10 | Runtime Permissions / Multimedia setup | Khảo sát multimedia SDK và runtime permissions | Thành viên 3 | Thành viên 1 | 90% | ✅ Dependency, manifest permissions và `PermissionHelper` đã có | Kiểm thử quyền trên thiết bị thật |
| Tuần 2 | 05/10 - 11/10 | Xác thực / User Profile | Đăng ký, đăng nhập, đăng xuất và profile Firestore | Thành viên 1 | Thành viên 2 | 90% | ✅ `AuthRepository`, `AuthViewModel`, User model và unit tests đã có | Bổ sung reset password và hoàn thiện xử lý profile |
| Tuần 2 | 05/10 - 11/10 | Quản lý tài khoản / Profile UI | Login/Register/Profile UI | Thành viên 2 | Thành viên 1 | 80% | ✅ Màn hình chính đã có; một số action profile vẫn là placeholder | Nối avatar upload, edit profile và privacy |
| Tuần 3 | 12/10 - 18/10 | Danh bạ / Kết bạn | Danh bạ, kết bạn và tìm kiếm user | Thành viên 1 | Thành viên 2 | 0% | ⏳ Chưa có repository, model hoặc UI end-to-end | Ưu tiên sau khi hoàn thành chat data model |
| Tuần 3 | 12/10 - 18/10 | Chat 1-1 / Realtime Messaging | Chat 1-1 realtime, message model và RecyclerView | Thành viên 2 | Thành viên 1 | 0% | ⏳ `ChatsFragment` hiện mới là placeholder | Tạo `ChatRepository`, `Message`, `ChatActivity` và snapshot listener |
| Tuần 4 | 19/10 - 25/10 | Media Sharing / Media Viewer | Photo Picker, nén ảnh, metadata và media viewer | Thành viên 3 | Thành viên 2 | 75% | 🟡 Helper/viewer đã có; chưa gửi media vào chat | Tích hợp Firebase Storage và message attachment |
| Tuần 4 | 19/10 - 25/10 | Media Sharing / Firebase Storage | Firebase Storage upload cho avatar/media | Thành viên 1 | Thành viên 3 | 0% | ⏳ Chưa có Storage repository hoặc progress callback | Implement upload, download URL và Storage rules |
| Tuần 5 | 26/10 - 01/11 | Voice Messaging | Voice recorder/player và waveform | Thành viên 3 | Thành viên 2 | 65% | 🟡 Recorder/player đã có; chưa upload hoặc tạo voice message | Nối gesture UI, Storage upload và message metadata |
| Tuần 5 | 26/10 - 01/11 | Location Sharing | Location helper, map preview và location message | Thành viên 3 | Thành viên 1, 2 | 55% | 🟡 Có helper/viewer; API key còn placeholder và chưa gửi vào chat | Cấu hình Maps thật, tạo location message và kiểm thử GPS |
| Tuần 6 | 02/11 - 08/11 | Group Chat | Group chat, member management và group rules | Thành viên 1 | Thành viên 2 | 0% | ⏳ Chưa triển khai | Hoàn thành chat 1-1 trước, sau đó mở rộng schema group |
| Tuần 6 | 02/11 - 08/11 | Call System / Audio-Video Call | ZegoCloud audio/video call | Thành viên 3 | Thành viên 2 | 25% | 🟡 Có `ZegoCallHelper`; AppID/AppSign mẫu, chưa có UI gọi thực tế | Cấu hình credential an toàn, nút gọi và test 2 thiết bị |
| Tuần 7 | 09/11 - 15/11 | Push Notification / FCM | FCM push notification | Thành viên 1 | Thành viên 2, 3 | 0% | ⏳ Chưa có `FirebaseMessagingService` | Lưu token, tạo payload và xử lý background notification |
| Tuần 7 | 09/11 - 15/11 | Security / Privacy | PIN/biometric và bảo mật hội thoại | Thành viên 2 | Thành viên 1 | 0% | ⏳ Chưa triển khai | Chốt phạm vi bảo mật tối thiểu cho bản demo |
| Tuần 8 | 16/11 - 22/11 | QA / Integration Testing | Integration test, permission/network/device QA | Cả nhóm | — | 20% | 🟡 Unit tests 19/19 pass; chưa test end-to-end trên thiết bị thật | Test Auth, chat, upload, voice, location và call |
| Tuần 8 | 16/11 - 22/11 | Release / Documentation | Release APK/AAB, báo cáo và demo | Cả nhóm | — | 20% | 🟡 Debug APK build thành công; release verification chưa hoàn tất | Chạy release build, đo kích thước và cập nhật báo cáo |

# **Giai đoạn 4: Kiểm thử**

| Hạng mục công việc | Phân hệ | Thành viên phụ trách | Thời gian thực hiện | Tiến độ | Trạng thái |
| :--- | :--- | :--- | :--- | :---: | :--- |
| Xây dựng và rà soát Unit Test cho Authentication, User và Multimedia | Backend / Multimedia | Bảo Trân, Quốc An | 23/11/2026 - 24/11/2026 | 100% | ✅ Hoàn thành |
| Kiểm thử luồng đăng ký, đăng nhập, đăng xuất và đặt lại mật khẩu | Backend | Bảo Trân | 23/11/2026 - 25/11/2026 | 0% | ⏳ Chưa hoàn thành |
| Kiểm thử danh bạ, danh sách bạn bè và lời mời kết bạn | Backend / Frontend | Bảo Trân, Thảo Trinh | 24/11/2026 - 27/11/2026 | 0% | ⏳ Chưa hoàn thành |
| Kiểm thử tin nhắn realtime, phân trang và đồng bộ dữ liệu | Backend / Frontend | Bảo Trân, Thảo Trinh | 24/11/2026 - 28/11/2026 | 0% | ⏳ Chưa hoàn thành |
| Kiểm thử upload avatar, ảnh, video và tệp tin đa phương tiện | Multimedia / Backend | Quốc An, Bảo Trân | 25/11/2026 - 29/11/2026 | 0% | ⏳ Chưa hoàn thành |
| Kiểm thử ghi âm, phát tin nhắn thoại và chia sẻ vị trí | Multimedia | Quốc An | 25/11/2026 - 29/11/2026 | 0% | ⏳ Chưa hoàn thành |
| Kiểm thử quyền Camera, Microphone, Bộ nhớ và vị trí trên thiết bị thật | Multimedia / Frontend | Quốc An, Thảo Trinh | 27/11/2026 - 30/11/2026 | 0% | ⏳ Chưa hoàn thành |
| Kiểm thử nhóm chat, phân quyền Admin và quản lý thành viên | Backend / Frontend | Bảo Trân, Thảo Trinh | 27/11/2026 - 30/11/2026 | 0% | ⏳ Chưa hoàn thành |
| Kiểm tra Firebase Security Rules và truy cập trái phép | Backend | Bảo Trân | 28/11/2026 - 30/11/2026 | 0% | ⏳ Chưa hoàn thành |
| Kiểm thử cuộc gọi thoại/video ZegoCloud với hai thiết bị | Multimedia | Quốc An | 29/11/2026 - 02/12/2026 | 0% | ⏳ Chưa hoàn thành |
| Kiểm thử mạng yếu, mất kết nối, cuộc gọi GSM chen ngang và trường hợp app ở nền | Cả nhóm | Cả nhóm | 30/11/2026 - 03/12/2026 | 0% | ⏳ Chưa hoàn thành |
| Rà soát giao diện, Responsive UI và Dark Mode trên nhiều kích thước màn hình | Frontend | Thảo Trinh | 01/12/2026 - 04/12/2026 | 0% | ⏳ Chưa hoàn thành |
| Regression Test và sửa lỗi phát hiện trong kiểm thử tổng hợp | Cả nhóm | Cả nhóm | 04/12/2026 - 07/12/2026 | 0% | ⏳ Chưa hoàn thành |
| Đo hiệu năng, bộ nhớ đệm, rò rỉ bộ nhớ và thời gian khởi động | Cả nhóm | Cả nhóm | 05/12/2026 - 07/12/2026 | 0% | ⏳ Chưa hoàn thành |
| Đóng gói APK/AAB Release, kiểm tra kích thước và ký ứng dụng | Multimedia / Cả nhóm | Quốc An, Cả nhóm | 08/12/2026 - 09/12/2026 | 0% | ⏳ Chưa hoàn thành |
| Hoàn thành biên bản nghiệm thu, báo cáo kiểm thử và lỗi đã xử lý | Cả nhóm | Cả nhóm | 08/12/2026 - 10/12/2026 | 0% | ⏳ Chưa hoàn thành |
| Hoàn thành chương 3 và chương 4 báo cáo đồ án | Cả nhóm | Cả nhóm | 23/11/2026 - 10/12/2026 | 0% | ⏳ Chưa hoàn thành |

# **5\. Nguyên tắc kỹ thuật và Quy trình phối hợp**

* **IDE:** Android Studio.  
* **Quản lý mã nguồn:** Sử dụng Git. Mỗi thành viên làm việc trên nhánh `feature/[tên-tính-năng]` và thực hiện Pull Request vào nhánh `main` sau khi đã tự kiểm tra (Self-test) → Bắt buộc phải có reviewer cho PR (không tự review).  
* **Nguyên tắc Code:**  
  * Tuân thủ quy chuẩn đặt tên Java (CamelCase).  
  * Comment đầy đủ cho các hàm xử lý logic phức tạp.  
  * Tuyệt đối không sử dụng các ngôn ngữ khác ngoài Java trong logic xử lý.  
* **Phối hợp:** Kiểm tra tiến độ và giải quyết xung đột mã nguồn (Conflict) vào cuối mỗi tuần làm việc.

Duyệt bởi: Person  
Ngày phê duyệt: Date