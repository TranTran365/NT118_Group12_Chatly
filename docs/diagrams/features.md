# Sơ đồ chức năng và điều hướng

[← Danh mục sơ đồ](README.md)

## 1. Các nhóm chức năng

Sơ đồ chức năng dùng flowchart để dễ hiển thị trong Markdown. Các nhánh thể hiện chức năng đã có luồng trong source; chúng chưa đồng nghĩa đã được nghiệm thu end-to-end.

![Các nhóm chức năng](images/features-1.png)

<details>
<summary>Mã Mermaid</summary>

```mermaid
flowchart LR
    Person(["Người dùng Chatly"])
    Person --> Account["Tài khoản"]
    Person --> Social["Danh bạ và hội thoại"]
    Person --> Media["Multimedia trong chat"]
    Person --> Calls["Cuộc gọi 1-1"]
    Account --> Login["Đăng ký / đăng nhập / Google"]
    Account --> Profile["Hồ sơ / avatar / khôi phục mật khẩu"]
    Social --> Friends["Tìm người / lời mời kết bạn"]
    Social --> Chat["Chat 1-1 / nhóm cơ bản"]
    Social --> Message["Trả lời / reaction / thu hồi"]
    Media --> Photo["Chụp ảnh / chọn ảnh và video"]
    Media --> File["Tệp / tin nhắn thoại / vị trí"]
    Calls --> Audio["Lời mời gọi thoại"]
    Calls --> Video["Lời mời gọi video"]
```

</details>

Giới hạn hiện tại: nhóm chưa có luồng quản lý thành viên/đổi tên/rời nhóm hoàn chỉnh; chưa có gọi nhóm. Tích hợp gọi 1-1 cần cấu hình dịch vụ và kiểm thử thực tế.

## 2. Điều hướng chính

![Điều hướng màn hình chính](images/features-2.png)

<details>
<summary>Mã Mermaid</summary>

```mermaid
flowchart TD
    Splash["SplashActivity"] --> Session{"Đã đăng nhập?"}
    Session -- "Chưa" --> Welcome["WelcomeActivity"]
    Session -- "Rồi" --> Verify{"Email mật khẩu đã xác minh?"}
    Verify -- "Chưa" --> VerifyUI["VerifyEmailActivity"]
    Verify -- "Đã xác minh hoặc dùng Google" --> Main["MainActivity"]
    Welcome --> Login["LoginActivity"]
    Welcome --> Register["RegisterActivity"]
    Login --> Main
    Login --> VerifyUI
    Register --> VerifyUI
    Register -- "Google" --> Main
    VerifyUI -- "Đã xác minh" --> Edit["EditProfileActivity"]
    Main --> Chats["ChatsFragment"]
    Main --> Contacts["ContactsFragment"]
    Main --> Profile["ProfileFragment"]
    Chats --> NewChat["NewChatActivity"]
    Chats --> Chat["ChatActivity"]
    NewChat --> Chat
    Contacts --> Chat
    Profile --> Edit
    Chat --> Viewer["MediaViewerActivity"]
    Chat --> Camera["Ứng dụng camera hệ thống"]
    Chat --> Map["Ứng dụng bản đồ ngoài"]
```

</details>

Sơ đồ rút gọn các nhánh đăng nhập và điều hướng thường dùng. Sau xác minh email, `VerifyEmailActivity` mở `EditProfileActivity` và xóa task cũ; thao tác lưu hồ sơ hiện chỉ gọi `finish()`, chưa thấy điều hướng trực tiếp về `MainActivity`. `ChatActivity` mở camera hệ thống; vị trí ưu tiên mở bản đồ ngoài và có màn hình dự phòng trong app. Các Activity gọi cũ trong `ui/call` là khung giao diện, không biểu diễn là luồng gọi ZEGOCLOUD chính.

**Đối chiếu source:** [SplashActivity](../../app/src/main/java/com/group12/chatly/ui/splash/SplashActivity.java), [MainActivity](../../app/src/main/java/com/group12/chatly/MainActivity.java), [NewChatActivity](../../app/src/main/java/com/group12/chatly/ui/chat/NewChatActivity.java), [ChatMediaController](../../app/src/main/java/com/group12/chatly/ui/chat/ChatMediaController.java).
