# Sơ đồ kiến trúc

[← Danh mục sơ đồ](README.md)

## 1. Bối cảnh hệ thống

![Bối cảnh hệ thống](images/architecture-1.png)

<details>
<summary>Mã Mermaid</summary>

```mermaid
flowchart LR
    User["Người dùng"] --> App["Chatly Android"]
    App <--> Auth["Firebase Authentication"]
    App <--> DB["Cloud Firestore"]
    App <--> Storage["Firebase Storage"]
    App <--> FCM["Firebase Cloud Messaging"]
    App <--> Zego["ZEGOCLOUD Call Kit"]
    App <--> OS["Android: camera, micro, vị trí, tệp"]
    App -.->|Debug qua ADB reverse| Demo["Dịch vụ token demo trên máy tính"]
```

</details>

App nhận FCM và lưu token thiết bị, nhưng source hiện chưa có backend gửi thông báo. Dịch vụ token cục bộ chỉ dùng cho demo debug, không đại diện cho backend production; nhận cuộc gọi khi app đóng và cuộc gọi ZEGOCLOUD thật chưa được nghiệm thu.

## 2. Kiến trúc logic trong app

![Kiến trúc logic trong ứng dụng](images/architecture-2.png)

<details>
<summary>Mã Mermaid</summary>

```mermaid
flowchart TB
    subgraph UI["Giao diện Android"]
        AuthUI["Login / Register"]
        MainUI["Chats / Contacts / Profile"]
        ChatUI["ChatActivity"]
        MediaUI["ChatMediaController / MediaViewerActivity"]
    end

    subgraph State["Trạng thái và nghiệp vụ"]
        VM["Auth, Contact, Profile, Chats ViewModel"]
        Helpers["MediaPicker, Voice, Location, Permission"]
        Call["ZegoCallHelper"]
    end

    subgraph Data["Truy cập dữ liệu"]
        Repos["Auth / Contact / Chat / Storage Repository"]
        Models["User / Friendship / Chat / Message"]
    end

    AuthUI --> VM
    MainUI --> VM
    ChatUI --> MediaUI
    ChatUI --> Repos
    ChatUI --> Call
    MediaUI --> Helpers
    MediaUI --> Repos
    VM --> Repos
    Repos --> Models
    Repos <--> Firebase["Firebase Auth / Firestore / Storage"]
    Call <--> Zego["ZEGOCLOUD SDK"]
    Helpers <--> Android["Android APIs"]
```

</details>

Sơ đồ là cách nhóm các trách nhiệm chính. Source sử dụng ViewModel ở một số màn hình, đồng thời có màn hình/controller truy cập repository hoặc SDK trực tiếp; không phải mọi luồng đều đi qua ViewModel.

## 3. Quan hệ lớp cho chat và multimedia

![Quan hệ lớp chat và multimedia](images/architecture-3.png)

<details>
<summary>Mã Mermaid</summary>

```mermaid
classDiagram
    class ChatActivity
    class ChatMediaController
    class ChatRepository
    class StorageRepository
    class MediaPickerHelper
    class VoiceRecorderManager
    class VoicePlayerManager
    class LocationHelper
    class ZegoCallHelper
    class Message
    class Chat

    ChatActivity --> ChatMediaController : dieu khien
    ChatActivity --> ChatRepository : gui va nghe tin
    ChatActivity --> ZegoCallHelper : moi goi
    ChatMediaController --> MediaPickerHelper : chon va chup anh
    ChatMediaController --> VoiceRecorderManager : ghi am
    ChatMediaController --> VoicePlayerManager : phat am thanh
    ChatMediaController --> LocationHelper : lay vi tri
    ChatMediaController --> StorageRepository : upload
    ChatMediaController --> Message : tao tin media
    ChatRepository --> Message : ghi va doc
    ChatRepository --> Chat : ghi va doc
```

</details>

Sơ đồ chỉ chọn các lớp chính, không liệt kê toàn bộ thuộc tính, callback hoặc phụ thuộc gián tiếp.

**Đối chiếu source:** [ChatActivity](../../app/src/main/java/com/group12/chatly/ui/chat/ChatActivity.java), [ChatMediaController](../../app/src/main/java/com/group12/chatly/ui/chat/ChatMediaController.java), [ChatRepository](../../app/src/main/java/com/group12/chatly/data/repository/ChatRepository.java), [ZegoCallHelper](../../app/src/main/java/com/group12/chatly/multimedia/call/ZegoCallHelper.java).
