# Sơ đồ dữ liệu Firebase

[← Danh mục sơ đồ](README.md)

## 1. Quan hệ dữ liệu logic

Firestore là cơ sở dữ liệu tài liệu. Sơ đồ dưới đây dùng ký pháp ER để thể hiện quan hệ theo UID và document ID; Firestore không tự tạo khóa ngoại hay ràng buộc SQL. Danh sách thuộc tính được rút gọn từ model và repository.

![Quan hệ dữ liệu logic](images/database-1.png)

<details>
<summary>Mã Mermaid</summary>

```mermaid
erDiagram
    USERS ||--o{ FRIENDSHIPS : requesterId
    USERS ||--o{ FRIENDSHIPS : receiverId
    USERS }o--o{ CHATS : participants
    CHATS ||--o{ MESSAGES : contains
    USERS ||--o{ MESSAGES : senderId
    USERS ||--o{ CALL_ROOMS : callerId
    USERS ||--o{ CALL_ROOMS : receiverId

    USERS {
        string userId PK
        string displayName
        string email
        string phoneNumber
        string avatarUrl
        string fcmToken
        timestamp createdAt
    }
    FRIENDSHIPS {
        string friendshipId PK
        string requesterId
        string receiverId
        string status
        timestamp createdAt
        timestamp updatedAt
    }
    CHATS {
        string chatId PK
        string type
        string name
        array participants
        array adminIds
        map lastMessage
        map unreadCount
        map lastReadAt
        map typingAt
        timestamp updatedAt
    }
    MESSAGES {
        string messageId PK
        string chatId
        string senderId
        string receiverId
        string type
        string content
        map fileMetaData
        array readBy
        map reactions
        string replyToMessageId
        boolean deleted
        timestamp createdAt
    }
    CALL_ROOMS {
        string callRoomId PK
        string callerId
        string receiverId
        string callType
        string callStatus
        timestamp createdAt
        timestamp updatedAt
    }
```

</details>

- `participants` là mảng UID trong document chat; `receiverId` của tin nhắn có thể rỗng đối với nhóm. Tin trả lời lưu ID tin gốc, không sao chép toàn bộ nội dung.
- `CALL_ROOMS` là cấu trúc được khai báo trong `CallRepository` và rules. Chưa thấy luồng lời mời ZEGOCLOUD hiện tại gọi các phương thức tạo/cập nhật phòng đó; không nên trình bày là lịch sử cuộc gọi đã hoạt động.
- Thông tin email, số điện thoại và FCM token hiện nằm cùng hồ sơ. Cần rà soát và tách dữ liệu nhạy cảm trước khi dùng dữ liệu thật.

## 2. Cấu trúc đường dẫn và lưu tệp

![Đường dẫn Firestore và Storage](images/database-2.png)

<details>
<summary>Mã Mermaid</summary>

```mermaid
flowchart TB
    DB["Cloud Firestore"] --> Users["users / userId"]
    DB --> Friends["friendships / friendshipId"]
    DB --> Chats["chats / chatId"]
    Chats --> Msg["messages / messageId"]
    DB --> Rooms["call_rooms / callRoomId: khung"]

    Store["Firebase Storage"] --> Avatar["users / userId / avatar.jpg"]
    Store --> Files["chats / chatId / image, video hoặc file / fileName"]
    Store --> Voices["chats / chatId / voices / fileName.m4a"]
    Msg -.->|Download URL trong content| Files
    Msg -.->|Download URL trong content| Voices
    Users -.->|avatarUrl| Avatar
```

</details>

- ID chat 1-1 được tạo theo dạng `direct_{uid1}_{uid2}` với hai UID được sắp xếp; ID kết bạn cũng ghép hai UID đã sắp xếp. Chat nhóm dùng tiền tố `group_`.
- Tin vị trí lưu tọa độ trong nội dung/metadata Firestore, không cần object Storage. Tin ảnh, video, tệp và voice lưu URL cùng metadata trong document tin nhắn.
- Index trong source phục vụ truy vấn `chats` theo `participants` và `updatedAt`; xem [firestore.indexes.json](../../firestore.indexes.json).

## 3. Quyền truy cập theo rules trong source

![Quyền truy cập theo rules](images/database-3.png)

<details>
<summary>Mã Mermaid</summary>

```mermaid
flowchart TD
    Request["Yêu cầu từ app"] --> Signed{"Đã đăng nhập Firebase?"}
    Signed -- "Không" --> Deny["Từ chối"]
    Signed -- "Có" --> Kind{"Dữ liệu nào?"}
    Kind -- "Hồ sơ users" --> Profile["Đọc: tài khoản đã đăng nhập; ghi: chủ hồ sơ"]
    Kind -- "Chat / tin / tệp chat" --> Member{"UID thuộc participants?"}
    Member -- "Không" --> Deny
    Member -- "Có" --> Detail["Kiểm tra thêm thao tác và nội dung theo rules"]
    Kind -- "Lời mời kết bạn" --> Friend["Kiểm tra requesterId / receiverId và trạng thái"]
```

</details>

Đây là sơ đồ **tóm tắt**, không thay thế việc đọc rules. Các file [Firestore Rules](../../firestore.rules) và [Storage Rules](../../storage.rules) nằm trong source; chưa xác nhận chúng đã được triển khai trên Firebase thật. URL tải tệp có token có thể được chia sẻ; thu hồi tin hiện chưa xóa object hoặc thu hồi URL đã cấp.

**Đối chiếu source:** [models](../../app/src/main/java/com/group12/chatly/data/model/), [ChatRepository](../../app/src/main/java/com/group12/chatly/data/repository/ChatRepository.java), [ContactRepository](../../app/src/main/java/com/group12/chatly/data/repository/ContactRepository.java), [StorageRepository](../../app/src/main/java/com/group12/chatly/data/repository/StorageRepository.java), [CallRepository](../../app/src/main/java/com/group12/chatly/data/repository/CallRepository.java).
