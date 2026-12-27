# 📱 Chatly - Multimedia Communication App for Android

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android Platform" />
  <img src="https://img.shields.io/badge/Language-Java-ED8B00?style=for-the-badge&logo=java&logoColor=white" alt="Java Language" />
  <img src="https://img.shields.io/badge/Backend-Firebase-FFCA28?style=for-the-badge&logo=firebase&logoColor=black" alt="Firebase BaaS" />
  <img src="https://img.shields.io/badge/Architecture-MVVM-0052CC?style=for-the-badge" alt="MVVM Architecture" />
  <img src="https://img.shields.io/badge/Course-NT118-red?style=for-the-badge" alt="Course NT118" />
</p>

---

## 1. Giới thiệu dự án

**Chatly** là ứng dụng giao tiếp trực tuyến đa phương tiện (Multimedia Real-time Messaging & Calling) dành cho hệ điều hành Android, được phát triển bởi **Nhóm 12** trong khuôn khổ môn học **Phát triển ứng dụng trên thiết bị di động (NT118)**.

Ứng dụng được viết hoàn toàn bằng ngôn ngữ **Java**, áp dụng mô hình kiến trúc **MVVM (Model-View-ViewModel)** cùng nền tảng **Firebase BaaS**. Source hiện có chat 1-1 và đã nối các luồng multimedia cơ bản; cần cấu hình dịch vụ và kiểm thử trên thiết bị trước khi nghiệm thu.

## 2. Tiến độ thực tế

> Cập nhật: 07/12/2026. Trạng thái phản ánh mã nguồn hiện có; chi tiết và giới hạn kiểm thử multimedia ở [báo cáo tiến độ](docs/Multimedia_Progress.md).

| Trạng thái | Ý nghĩa |
| :--- | :--- |
| ✅ Hoàn thành | Đã có mã nguồn và đã được kiểm thử/build ở mức hiện tại. |
| 🟡 Có khung/helper | Đã có lớp hỗ trợ hoặc UI nền, nhưng chưa nối thành luồng người dùng hoàn chỉnh. |
| ⏳ Chưa triển khai | Chưa có implementation tương ứng trong mã nguồn chính. |

| Hạng mục | Trạng thái | Ghi chú |
| :--- | :---: | :--- |
| Firebase Authentication: đăng ký, đăng nhập, đăng xuất | ✅ | Có `AuthRepository` và `AuthViewModel`. |
| Hồ sơ người dùng và đọc profile | ✅ | Lưu/đọc document `users` trên Firestore. |
| UI Splash, Welcome, Login, Register, Main, Profile | ✅ | Đã có layout và navigation nền. |
| Ảnh, video, camera và tệp trong chat | 🟡 | Đã nối chọn/chụp, upload Storage, gửi message và mở nội dung; chưa kiểm thử end-to-end trên thiết bị. |
| Tin nhắn thoại | 🟡 | Đã nối ghi, hủy, gửi và phát; chưa kiểm thử phần cứng và mạng thực tế. |
| Chia sẻ vị trí | 🟡 | Đã nối xin quyền, xác nhận tọa độ, gửi và mở bản đồ; Maps API key vẫn là placeholder. |
| ZegoCloud call | 🟡 | Có helper và UI nền, nhưng credential/lifecycle chưa được cấu hình và chưa có cuộc gọi thực tế. |
| Chat 1-1 realtime và danh bạ | 🟡 | Có model, repository và màn hình; cần kiểm thử tích hợp. Group chat chưa hoàn thiện. |
| Firebase Storage, FCM, bảo mật hội thoại | 🟡 | Có code Storage và FCM; cần triển khai rules, kiểm thử và giới hạn quyền theo thành viên hội thoại. |

Debug APK đã build thành công và **41/41 unit test** đã pass. Bản build này chưa có `app/google-services.json`, vì vậy chưa thể xác nhận các luồng Firebase hoặc multimedia trên thiết bị.

---

## 3. Hệ thống tính năng chính

| Phân hệ | Tính năng | Mô tả chi tiết |
| :--- | :--- | :--- |
| **Cốt lõi (Core)** | Xác thực & Hồ sơ | ✅ Đăng ký, đăng nhập, đăng xuất và đọc profile; source có luồng upload avatar. |
| | Danh bạ & Kết bạn | 🟡 Có màn hình và repository; cần kiểm thử tích hợp. |
| | Chat 1-1 Thời gian thực | 🟡 Có ChatActivity, message repository và listener; cần kiểm thử hai thiết bị. |
| **Đa phương tiện (Multimedia)** | Chia sẻ Media | 🟡 Đã nối chọn/chụp, upload, gửi và xem; cần kiểm thử thực tế. |
| | Tin nhắn thoại (Voice) | 🟡 Đã nối ghi âm, upload, gửi và phát; cần kiểm thử thực tế. |
| | Chia sẻ vị trí | 🟡 Đã nối lấy, xác nhận, gửi và mở tọa độ; cần kiểm thử thực tế. |
| **Nâng cao (Advanced)** | Trò chuyện nhóm (Group Chat) | ⏳ Chưa triển khai. |
| | Gọi thoại & Video Call | 🟡 Có Zego helper và UI nền; chưa cấu hình credential thật và chưa hoàn tất tích hợp gọi. |
| | Bảo mật & Riêng tư | ⏳ Chưa triển khai PIN/biometric. |
| | Thông báo đẩy (FCM) | 🟡 Có service và đồng bộ token; chưa xác nhận thông báo đầu cuối. |

---

## 4. Kiến trúc & Công nghệ sử dụng

* **Ngôn ngữ:** Java (JDK 17+)
* **Nền tảng mục tiêu:** Android SDK (Min SDK: 26 / Target SDK: 36)
* **Kiến trúc ứng dụng:** MVVM (Model-View-ViewModel) + Repository Pattern
* **Nền tảng dịch vụ (Backend as a Service):**
  * **Firebase Authentication:** Quản lý xác thực người dùng.
  * **Cloud Firestore:** Cơ sở dữ liệu NoSQL thời gian thực lưu trữ tin nhắn, người dùng, nhóm.
  * **Firebase Storage:** Lưu trữ tệp media (hình ảnh, video, âm thanh, tài liệu).
  * **Firebase Cloud Messaging (FCM):** Dịch vụ thông báo đẩy (Push Notifications).
* **Thư viện & SDK bên thứ ba:**
  * **Image Loading:** Glide / Picasso
  * **Media Handling:** Android CameraX, AndroidX Media3 / ExoPlayer
  * **Call RTC Engine:** ZegoCloud RTC / Agora RTC SDK
  * **UI Components:** Material Design 3, CircleImageView, Lottie Animations

---

## 5. Cấu trúc thư mục mã nguồn

```
NT118_Group12_Chatly/
├── app/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/com/group12/chatly/
│   │   │   │   ├── data/
│   │   │   │   │   ├── model/          # Data Models (User, Message, Chat, Group...)
│   │   │   │   │   ├── remote/         # Firebase Service Wrappers
│   │   │   │   │   └── repository/     # Repositories (Auth, Chat, User...)
│   │   │   │   ├── ui/
│   │   │   │   │   ├── auth/           # Login, Register, Forgot Password
│   │   │   │   │   ├── main/           # MainActivity & Navigation Tabs
│   │   │   │   │   ├── chat/           # 1-1 Chat, Group Chat, Adapters
│   │   │   │   │   ├── contact/        # Contacts, Search Users, Friend Requests
│   │   │   │   │   ├── media/          # Media Viewer, Camera, Audio Player
│   │   │   │   │   ├── call/           # Audio/Video Call Activities
│   │   │   │   │   └── profile/        # User Profile, Settings, Security
│   │   │   │   ├── viewmodel/          # MVVM ViewModels
│   │   │   │   ├── service/            # FCM Messaging Service, Call Service
│   │   │   │   ├── utils/              # Helpers (Constants, Perms, Crypto, Date)
│   │   │   │   └── ChatlyApp.java      # Application Class
│   │   │   ├── res/                    # Layouts, Drawables, Values, Colors
│   │   │   └── AndroidManifest.xml
│   │   └── test/                       # Unit Tests
│   ├── google-services.json            # Cấu hình Firebase (Private)
│   └── build.gradle
├── docs/
│   ├── Timeline.md                     # Lộ trình 8 tuần & Phân công trách nhiệm
│   └── Project_Plan.md                 # Kế hoạch chi tiết, Kiến trúc & Data Model
├── README.md
└── build.gradle
```

---

## 6. Hướng dẫn cài đặt và chạy ứng dụng

### **Yêu cầu môi trường**
* **Android Studio:** Hedgehog (2023.1.1) hoặc mới hơn
* **JDK:** Java Development Kit 21
* **Thiết bị:** Thiết bị thật chạy Android 8.0 (API 26) trở lên hoặc Android Emulator

### **Các bước thiết lập**
1. **Clone mã nguồn từ GitHub:**
   ```bash
   git clone https://github.com/TranTran365/NT118_Group12_Chatly.git
   cd NT118_Group12_Chatly
   ```
2. **Cấu hình Firebase:**
   * Truy cập [Firebase Console](https://console.firebase.google.com/) và chọn dự án của nhóm.
   * Đăng ký ứng dụng Android với package name: `com.group12.chatly` nếu chưa có.
   * Tải tệp `google-services.json` và đặt vào thư mục `/app/`.
   * Bật các dịch vụ: **Authentication** (Email/Password), **Cloud Firestore**, **Storage**, và **Cloud Messaging**.
   * Nếu dùng đăng nhập Google: bật nhà cung cấp Google, cấu hình SHA-1 của bản debug cho ứng dụng Android trong Firebase và tải lại `google-services.json` để có Web Client ID.
   * Có thể build khi thiếu file trên, nhưng cần cấu hình Firebase thật để chạy các luồng xác thực và chat. Nút đăng nhập Google sẽ báo chưa cấu hình nếu thiếu Web Client ID.
3. **Mở dự án:**
   * Mở **Android Studio** -> chọn `Open Project` -> trỏ tới thư mục `NT118_Group12_Chatly`.
   * Chờ Gradle đồng bộ (Sync Project with Gradle Files).
4. **Build & Chạy ứng dụng:**
   * Chọn thiết bị máy ảo (Emulator) hoặc cắm thiết bị thật (bật USB Debugging).
   * Nhấn nút **Run (Shift + F10)** để build và cài đặt ứng dụng.

---

## 7. Lộ trình phát triển (8 Tuần - Incremental Model)

| Giai đoạn | Thời gian | Trọng tâm công việc | Tài liệu chi tiết |
| :--- | :--- | :--- | :---: |
| **Khởi động** | Tuần 1 | Khởi tạo dự án, thiết lập Firebase, cấu trúc MVVM và quy chuẩn Git Flow. | [Xem Plan](docs/Project_Plan.md#tuần-1-khởi-động---kiến-trúc--thiết-lập-nền-tảng) |
| **Increment 1** | Tuần 2 - 3 | 🟡 Auth/profile nền đã có; danh bạ và nhắn tin 1-1 vẫn chờ triển khai. | [Xem Plan](docs/Project_Plan.md#tuần-2--3-increment-1---xác-thực-người-dùng--giao-tiếp-cơ-bản) |
| **Increment 2** | Tuần 4 - 5 | 🟡 Có helper multimedia; chưa có upload và message integration. | [Xem Plan](docs/Project_Plan.md#tuần-4--5-increment-2---đa-phương-tiện-multimedia) |
| **Increment 3** | Tuần 6 | ⏳ Group chat chưa có; Zego mới dừng ở helper/config. | [Xem Plan](docs/Project_Plan.md#tuần-6-increment-3---tính-năng-nâng-cao-group-chat--call-system) |
| **Hoàn thiện** | Tuần 7 - 8 | 🟡 Unit tests/debug build đã pass; FCM, security và release QA còn lại. | [Xem Plan](docs/Project_Plan.md#tuần-7--8-hoàn-thiện-tích-hợp--qc-testing--deployment) |

> Tham khảo tài liệu chi tiết: [`docs/Timeline.md`](docs/Timeline.md) và [`docs/Project_Plan.md`](docs/Project_Plan.md).

---

## 8. Phân công trách nhiệm (Nhóm 12)

| Thành viên | Vai trò | Trách nhiệm chính | Kế hoạch chi tiết |
| :--- | :--- | :--- | :---: |
| **Thành viên 1** | **Backend & Data Lead** | Cấu hình Firebase (Auth, Firestore, Storage), thiết kế Data Schema, triển khai Repositories, xử lý logic Realtime & Cloud Messaging. | [Chi tiết](docs/Project_Plan.md) |
| **Thành viên 2** | **UI/UX & Chat Lead** | Thiết kế Layouts XML, quản lý Activities/Fragments, xử lý RecyclerView chat, tối ưu trải nghiệm người dùng & tính năng bảo mật. | [Chi tiết](docs/Project_Plan.md) |
| **Thành viên 3** | **Multimedia Lead** | Xử lý Runtime Permissions, tích hợp CameraX/Photo Picker, Voice Record/Player, Google Maps & ZegoCloud Call SDK. | [Xem Plan TV3](docs/Member3_Plan.md) |

---

## 9. Quy chuẩn đóng góp mã nguồn (Git Workflow)

* **Nhánh chính:**
  * `main`: Nhánh ổn định, chứa các phiên bản phát hành chính thức.
  * `develop`: Nhánh tích hợp các tính năng trước khi release.
  * `feature/[tên-tính-năng]`: Nhánh phát triển của từng thành viên (vd: `feature/auth-login`, `feature/voice-message`).
* **Quy tắc làm việc:**
  1. Luôn tạo nhánh mới từ `develop` để làm việc.
  2. Không commit trực tiếp vào `main` và `develop`.
  3. Mở **Pull Request (PR)** vào `develop` sau khi đã tự kiểm tra (Self-test) kỹ lưỡng.
  4. **Bắt buộc có ít nhất 1 thành viên review và phê duyệt (Approve)** mới được merge PR.
  5. Tuân thủ định dạng commit message: `feat:`, `fix:`, `refactor:`, `docs:`, `chore:`.
