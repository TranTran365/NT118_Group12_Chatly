# **Kế hoạch Phát triển Dự án: Ứng dụng giao tiếp trực tuyến đa phương tiện cho Android**

Tài liệu này chi tiết hóa lộ trình phát triển và phân chia trách nhiệm cho dự án ứng dụng Android sử dụng ngôn ngữ Java, tuân thủ mô hình Incremental Model nhằm đảm bảo tính ổn định và khả năng mở rộng của sản phẩm.

# **1\. Thông tin chung**

* **Tên đề tài:** Ứng dụng giao tiếp trực tuyến đa phương tiện cho Android.  
* **Ngôn ngữ lập trình:** Java (Android SDK).  
* **Nền tảng dịch vụ:** Firebase (BaaS \- Authentication, Firestore, Storage, Cloud Messaging).  
* **Mô hình phát triển:** Incremental Model (Phát triển lũy tiến qua các phân đoạn).

# **2\. Hệ thống tính năng chi tiết**

> **Cập nhật 27/12/2026:** Đánh giá theo mã nguồn trong workspace, bao gồm các thay đổi chưa commit. “Đã có trong source” không đồng nghĩa với đã nghiệm thu trên Firebase hoặc thiết bị thật; các mốc thời gian bên dưới vẫn là kế hoạch ban đầu.

* **Tính năng cốt lõi (Core):**
  * ✅ Xác thực: Có đăng ký, đăng nhập, đăng xuất, khôi phục mật khẩu và luồng đăng nhập Google; cần kiểm thử với cấu hình và tài khoản thật.
  * ✅ Hồ sơ và danh bạ: Có sửa hồ sơ, upload avatar, tìm người dùng, gửi/chấp nhận/từ chối lời mời và danh sách bạn bè.
  * ✅ Chat 1-1: Có gửi/nhận realtime, trạng thái đã đọc/đang gõ, trả lời, reaction và thu hồi tin nhắn.
* **Tính năng đa phương tiện (Multimedia):**
  * ✅ Ảnh/video, camera và tệp: Có chọn/chụp, upload Firebase Storage, gửi trong chat và xem hoặc mở tệp.
  * ✅ Tin nhắn thoại và vị trí: Có ghi/phát/gửi voice; xin quyền và xác nhận vị trí trước khi chia sẻ.
  * 🟡 Các luồng multimedia chưa được nghiệm thu end-to-end trên hai thiết bị với Firebase thật; Maps key nhúng vẫn là placeholder.
* **Tính năng mở rộng (Advanced):**
  * 🟡 Group chat: Có tạo nhóm và gửi tin cơ bản; chưa hoàn thiện quản lý thành viên, đổi tên, rời nhóm và gọi nhóm.
  * 🟡 Gọi thoại/video: Có lời mời ZEGOCLOUD và dịch vụ token tự động dành riêng cho demo debug; chưa xác nhận cuộc gọi thật, nhận cuộc gọi khi app đóng hoặc backend token production.
  * 🟡 Thông báo: Có FCM service nhận thông báo và cập nhật token; chưa có backend gửi thông báo và chưa nghiệm thu toàn bộ luồng.
  * ⏳ Bảo mật: Chưa triển khai PIN/biometric hoặc mã hóa đầu cuối hội thoại; Firestore/Storage Rules có trong source nhưng cần rà soát và triển khai lên Firebase của nhóm.

**Kiểm chứng gần nhất:** Ngày 27/12, build debug thành công, 51/51 unit test Android và 5/5 test dịch vụ token demo pass. Theo [báo cáo multimedia](Multimedia_Progress.md), lần kiểm thử trước ghi nhận build release và 8/8 test Rules trên Firebase Emulator; chưa chứng minh rules đã được triển khai hoặc các luồng chạy đúng trên Firebase thật. Ngày 21/12, APK debug đã cài trên máy ảo `Pixel_10`; việc cài lên `Pixel_10_2` chưa được xác nhận do máy không phản hồi.

# **3\. Phân bổ nhân sự và Trách nhiệm**

| Thành viên | Vai trò chủ chốt | Trách nhiệm chi tiết |
| :---- | :---- | :---- |
| Person | **Backend & Data Lead** | Thiết lập cấu trúc Firebase, thiết kế sơ đồ dữ liệu (Firestore), viết logic Auth, xây dựng DAO/Repository pattern. |
| Person | **UI/UX & Chat Lead** | Thiết kế Layout (XML), quản lý Activity/Fragment, xử lý RecyclerView cho tin nhắn, tối ưu hóa luồng trải nghiệm người dùng. |
| Person | **Multimedia Lead** | Quản lý Permission (Runtime), tích hợp CameraX/MediaRecorder APIs, xử lý tải lên/tải xuống tệp (Firebase Storage), tích hợp Third-party Call SDK. |

# **4\. Timeline chi tiết và phân công**

> **Cập nhật:** 27/12/2026. Trạng thái phản ánh workspace hiện tại; các thay đổi chưa nhất thiết đã được commit hoặc merge vào `main`. Cột tiến độ dùng trạng thái thay cho phần trăm ước lượng khi chưa có tiêu chí nghiệm thu đo được.

| Tuần / mốc | Thời gian dự kiến | Function / Phân hệ | Hạng mục chi tiết | Phụ trách chính | Phối hợp | Tiến độ | Trạng thái / kết quả hiện tại | Việc tiếp theo |
| :--- | :--- | :--- | :--- | :--- | :--- | :---: | :--- | :--- |
| Tuần 1 | 28/09 - 04/10 | Nền tảng / Firebase | Android project, Firebase, MVVM | Thành viên 1 | Thành viên 2, 3 | ✅ Có trong source | Có Auth, Firestore, Storage và rules cho hội thoại/tệp | Rà soát và triển khai rules/index trên Firebase của nhóm |
| Tuần 1 | 28/09 - 04/10 | UI nền / Navigation | Theme, Splash, Welcome và navigation | Thành viên 2 | Thành viên 1 | ✅ Có trong source | Các màn hình nền đã có; debug build thành công | Rà soát giao diện và điều hướng trên thiết bị thật |
| Tuần 1 | 28/09 - 04/10 | Runtime Permissions / Multimedia | SDK và quyền truy cập | Thành viên 3 | Thành viên 1 | 🟡 Chờ kiểm thử | Có khai báo quyền và `PermissionHelper` cho các luồng liên quan | Thử cấp/từ chối quyền camera, micro và vị trí trên thiết bị |
| Tuần 2 | 05/10 - 11/10 | Xác thực / User Profile | Đăng ký, đăng nhập, đăng xuất, đặt lại mật khẩu | Thành viên 1 | Thành viên 2 | 🟡 Chờ kiểm thử | Có Firebase Auth, profile Firestore và luồng đăng nhập Google | Test Google, xác thực email và khôi phục mật khẩu với tài khoản thật |
| Tuần 2 | 05/10 - 11/10 | Quản lý tài khoản / Profile UI | Profile, sửa thông tin và avatar | Thành viên 2 | Thành viên 1 | 🟡 Chờ kiểm thử | Có UI chỉnh sửa hồ sơ và upload avatar | Test cập nhật, lỗi upload và quyền riêng tư |
| Tuần 3 | 12/10 - 18/10 | Danh bạ / Kết bạn | Tìm người dùng và lời mời kết bạn | Thành viên 1 | Thành viên 2 | 🟡 Chờ kiểm thử | Có tìm kiếm, gửi/chấp nhận/từ chối lời mời và danh sách bạn | Nghiệm thu với ít nhất hai tài khoản |
| Tuần 3 | 12/10 - 18/10 | Chat 1-1 / Realtime | Tin nhắn và đồng bộ | Thành viên 2 | Thành viên 1 | 🟡 Chờ kiểm thử | Có model, repository, UI, listener, reply, reaction và thu hồi | Test hai tài khoản, đồng bộ, mất mạng và phân trang |
| Tuần 4 | 19/10 - 25/10 | Media Sharing / Viewer | Ảnh, video, camera và tệp | Thành viên 3 | Thành viên 2 | 🟡 Chờ kiểm thử | Có chọn/chụp, upload, gửi và xem/mở nội dung | Test nhiều định dạng, giới hạn dung lượng và lỗi upload |
| Tuần 4 | 19/10 - 25/10 | Firebase Storage | Upload avatar/media và rules | Thành viên 1 | Thành viên 3 | 🟡 Chờ triển khai | Có `StorageRepository`, luồng upload và Storage Rules trong source | Rà soát rules, quyền truy cập, retry và dọn tệp thất bại |
| Tuần 5 | 26/10 - 01/11 | Voice Messaging | Ghi, gửi và phát voice | Thành viên 3 | Thành viên 2 | 🟡 Chờ kiểm thử | Có ghi, hủy, upload, gửi và phát/dừng tiếp tục | Test quyền micro, âm thanh hai phía và gián đoạn khi ghi |
| Tuần 5 | 26/10 - 01/11 | Location Sharing | Vị trí và tin nhắn vị trí | Thành viên 3 | Thành viên 1, 2 | 🟡 Chờ kiểm thử | Có xin quyền, xác nhận tọa độ, gửi và mở bản đồ ngoài; key Maps nhúng còn placeholder | Test GPS, từ chối quyền và cấu hình key nếu cần bản đồ nhúng |
| Tuần 6 | 02/11 - 08/11 | Group Chat | Nhóm cơ bản và group rules | Thành viên 1 | Thành viên 2 | 🟡 Một phần | Có tạo nhóm 3–30 người và gửi tin/media; thành viên cố định lúc tạo | Test với ba tài khoản; bổ sung quản lý, đổi tên và rời nhóm |
| Tuần 6 | 02/11 - 08/11 | Call System / Audio-Video | Lời mời ZEGOCLOUD và token demo | Thành viên 3 | Thành viên 2 | 🟡 Chờ kiểm thử | Có nút gọi, quyền micro/camera và cấp/gia hạn token tự động cho debug; chưa nghiệm thu cuộc gọi thật | Cấu hình dịch vụ, test hai thiết bị và xử lý cuộc gọi thường chen ngang |
| Tuần 7 | 09/11 - 15/11 | Push Notification / FCM | Nhận FCM và token | Thành viên 1 | Thành viên 2, 3 | 🟡 Một phần | Có `ChatlyMessagingService`, nhận payload và cập nhật token | Hoàn thiện backend gửi và test foreground/background |
| Tuần 7 | 09/11 - 15/11 | Security / Privacy | Rules, quyền riêng tư, PIN/biometric | Thành viên 2 | Thành viên 1 | 🟡 Một phần | Có rules và test emulator; PIN/biometric, mã hóa đầu cuối chưa triển khai | Rà soát dữ liệu nhạy cảm, quyền truy cập và phạm vi bảo mật |
| Tuần 8 | 16/11 - 22/11 | QA / Integration Testing | Test tự động và thiết bị | Cả nhóm | — | 🟡 Một phần | 27/12: 51/51 unit test Android và 5/5 test token demo pass; trước đó 8/8 test Rules emulator pass | Test Firebase thật, multimedia, quyền, mạng và cuộc gọi thực tế |
| Tuần 8 | 16/11 - 22/11 | Release / Documentation | Release, báo cáo và demo | Cả nhóm | — | 🟡 Một phần | Có APK debug; APK release chưa ký đã build trước đó; có tài liệu tiến độ và kịch bản demo | Ký và kiểm thử release, đo kích thước và hoàn thiện báo cáo |

### Cuộc gọi điện thoại thường chen ngang cuộc gọi ZEGOCLOUD

- `ZegoCallHelper` hiện khởi tạo dịch vụ và gửi lời mời gọi; chưa thấy logic riêng trong source Chatly để theo dõi cuộc gọi điện thoại, xử lý mất audio focus, thông báo/giữ cuộc gọi ZEGOCLOUD hoặc khôi phục theo chính sách của app.
- Manifest sau khi merge có `READ_PHONE_STATE` do thư viện ZEGOCLOUD thêm vào; việc khai báo quyền không chứng minh đã có xử lý nghiệp vụ hoặc quyền đã được cấp lúc chạy. SDK/Android có thể có hành vi mặc định, nhưng chưa được kiểm thử để kết luận kết quả trên project này.
- **Việc tiếp theo:** Chốt hành vi mong muốn khi nhận/từ chối/kết thúc cuộc gọi thường; khảo sát callback và API phù hợp của SDK, tránh tự bật lại micro/camera người dùng đã tắt; kiểm thử cuộc gọi thoại và video với thiết bị thật, ghi lại trạng thái hai phía trước/trong/sau gián đoạn.

Tham khảo: [Android – chia sẻ đầu vào âm thanh](https://developer.android.com/media/platform/sharing-audio-input) và [ZEGOCLOUD – trạng thái thiết bị từ xa](https://www.zegocloud.com/docs/real-time-voice-android/client-sdk/api-reference/enum). Cần đối chiếu API với phiên bản SDK thực tế trước khi triển khai.

# **Giai đoạn 4: Kiểm thử**

Thời gian trong bảng là kế hoạch ban đầu; kết quả kiểm thử chỉ tính theo bằng chứng đã ghi nhận.

| Hạng mục công việc | Phân hệ | Thành viên phụ trách | Thời gian dự kiến | Tiến độ | Trạng thái |
| :--- | :--- | :--- | :--- | :---: | :--- |
| Xây dựng và rà soát Unit Test cho Authentication, User và Multimedia | Backend / Multimedia | Bảo Trân, Quốc An | 23/11/2026 - 24/11/2026 | 🟡 Một phần | 27/12: 51/51 unit test Android pass; chưa đo độ phủ toàn bộ tính năng |
| Kiểm thử luồng đăng ký, đăng nhập, đăng xuất và đặt lại mật khẩu | Backend | Bảo Trân | 23/11/2026 - 25/11/2026 | 🟡 Một phần | Có unit test và thử luồng token với Auth Emulator; chưa nghiệm thu toàn bộ với Firebase thật |
| Kiểm thử danh bạ, danh sách bạn bè và lời mời kết bạn | Backend / Frontend | Bảo Trân, Thảo Trinh | 24/11/2026 - 27/11/2026 | ⏳ Chờ nghiệm thu | Cần test hai tài khoản trên Firebase của nhóm |
| Kiểm thử tin nhắn realtime, phân trang và đồng bộ dữ liệu | Backend / Frontend | Bảo Trân, Thảo Trinh | 24/11/2026 - 28/11/2026 | ⏳ Chờ nghiệm thu | Cần test hai thiết bị, mất mạng và khả năng phân trang |
| Kiểm thử upload avatar, ảnh, video và tệp tin đa phương tiện | Multimedia / Backend | Quốc An, Bảo Trân | 25/11/2026 - 29/11/2026 | ⏳ Chờ nghiệm thu | Chưa xác nhận end-to-end với Storage thật |
| Kiểm thử ghi âm, phát tin nhắn thoại và chia sẻ vị trí | Multimedia | Quốc An | 25/11/2026 - 29/11/2026 | ⏳ Chờ nghiệm thu | Cần test âm thanh, GPS và nội dung nhận được trên thiết bị thứ hai |
| Kiểm thử quyền Camera, Microphone, Bộ nhớ và vị trí trên thiết bị thật | Multimedia / Frontend | Quốc An, Thảo Trinh | 27/11/2026 - 30/11/2026 | ⏳ Chờ nghiệm thu | Cần thử cấp/từ chối quyền và các phiên bản Android |
| Kiểm thử nhóm chat, phân quyền Admin và quản lý thành viên | Backend / Frontend | Bảo Trân, Thảo Trinh | 27/11/2026 - 30/11/2026 | ⏳ Chờ nghiệm thu | Nhóm cơ bản có trong source; quản lý thành viên chưa hoàn thiện |
| Kiểm tra Firebase Security Rules và truy cập trái phép | Backend | Bảo Trân | 28/11/2026 - 30/11/2026 | 🟡 Một phần | Theo báo cáo 14/12: 8/8 test Rules trên emulator pass; chưa xác nhận triển khai lên Firebase thật |
| Kiểm thử cuộc gọi thoại/video ZEGOCLOUD với hai thiết bị | Multimedia | Quốc An | 29/11/2026 - 02/12/2026 | 🟡 Một phần | 27/12: 5/5 test token demo pass với dữ liệu giả; chưa xác nhận cuộc gọi thật |
| Kiểm thử mạng yếu, mất kết nối, cuộc gọi thường chen ngang và app ở nền | Cả nhóm | Cả nhóm | 30/11/2026 - 03/12/2026 | ⏳ Chờ nghiệm thu | Chưa có xử lý riêng trong app cho cuộc gọi thường chen ngang và chưa test kịch bản này |
| Rà soát giao diện, Responsive UI và Dark Mode trên nhiều kích thước màn hình | Frontend | Thảo Trinh | 01/12/2026 - 04/12/2026 | ⏳ Chưa xác nhận | Cần lập danh sách thiết bị và ghi kết quả |
| Regression Test và sửa lỗi phát hiện trong kiểm thử tổng hợp | Cả nhóm | Cả nhóm | 04/12/2026 - 07/12/2026 | ⏳ Chưa xác nhận | Cần thực hiện sau khi có kết quả kiểm thử tổng hợp |
| Đo hiệu năng, bộ nhớ đệm, rò rỉ bộ nhớ và thời gian khởi động | Cả nhóm | Cả nhóm | 05/12/2026 - 07/12/2026 | ⏳ Chưa xác nhận | Cần đo trên thiết bị và ghi số liệu |
| Đóng gói APK/AAB Release, kiểm tra kích thước và ký ứng dụng | Multimedia / Cả nhóm | Quốc An, Cả nhóm | 08/12/2026 - 09/12/2026 | 🟡 Một phần | Có APK release chưa ký từ lần build 14/12; chưa xác nhận ký và kiểm thử phát hành |
| Hoàn thành biên bản nghiệm thu, báo cáo kiểm thử và lỗi đã xử lý | Cả nhóm | Cả nhóm | 08/12/2026 - 10/12/2026 | ⏳ Chưa xác nhận | Cần cập nhật sau khi kiểm thử thực tế |
| Hoàn thành chương 3 và chương 4 báo cáo đồ án | Cả nhóm | Cả nhóm | 23/11/2026 - 10/12/2026 | ⏳ Chưa xác nhận | Cần đối chiếu tài liệu báo cáo của nhóm |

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
