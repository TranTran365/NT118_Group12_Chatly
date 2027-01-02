# Sơ đồ luồng chat và multimedia

[← Danh mục sơ đồ](README.md)

## 1. Tuần tự gửi tin nhắn

Ví dụ sau mô tả chat 1-1 sau khi hội thoại đã sẵn sàng. Chat nhóm dùng cùng luồng ghi chính, với danh sách thành viên của nhóm.

![Tuần tự gửi tin nhắn](images/chat-multimedia-1.png)

<details>
<summary>Mã Mermaid</summary>

```mermaid
sequenceDiagram
    actor A as Người gửi A
    participant UIA as ChatActivity A
    participant RepoA as ChatRepository A
    participant DB as Firestore
    participant RepoB as ChatRepository B
    participant UIB as ChatActivity B

    RepoB->>DB: Đăng ký listenForMessages(chatId)
    A->>UIA: Nhập nội dung và bấm gửi
    UIA->>UIA: Tạo Message TYPE_TEXT
    UIA->>RepoA: sendMessage(chatId, receiverId, message)
    RepoA->>DB: Batch ghi message và cập nhật chat
    alt Ghi thành công
        DB-->>RepoA: Kết quả thành công
        RepoA-->>UIA: Callback thành công
        DB-->>RepoB: Snapshot tin nhắn thay đổi
        RepoB-->>UIB: Danh sách Message
        UIB->>UIB: Cập nhật MessageAdapter
    else Ghi thất bại
        DB-->>RepoA: Lỗi
        RepoA-->>UIA: Callback lỗi
        UIA->>UIA: Thông báo và khôi phục nội dung phù hợp
    end
```

</details>

Batch cập nhật tin cuối, số tin chưa đọc và document tin nhắn. Snapshot có thể được Firestore phát từ cache hoặc máy chủ; sơ đồ chỉ mô tả trình tự chức năng, không bảo đảm thời điểm callback giữa hai thiết bị.

## 2. Tuần tự chụp và gửi ảnh

![Tuần tự chụp và gửi ảnh](images/chat-multimedia-2.png)

<details>
<summary>Mã Mermaid</summary>

```mermaid
sequenceDiagram
    actor User as Người gửi
    participant Chat as ChatActivity
    participant Media as ChatMediaController
    participant Camera as Camera hệ thống
    participant StorageRepo as StorageRepository
    participant Store as Firebase Storage
    participant ChatRepo as ChatRepository
    participant DB as Firestore

    Note over Chat,DB: Hội thoại đã được tạo hoặc tải và sẵn sàng
    User->>Media: Bấm camera hoặc chọn Đính kèm - Camera
    alt Chưa có quyền camera
        Media-->>User: Yêu cầu quyền
    end
    alt Có quyền và mở camera thành công
        Media->>Media: Tạo URI ảnh tạm qua FileProvider
        Media->>Camera: TakePicture(uri)
        Camera-->>Media: Thành công hoặc người dùng hủy
        alt Đã chụp và xác nhận
            Media->>Media: Kiểm tra kích thước, đọc metadata, nén ảnh
            Media->>StorageRepo: uploadChatMedia
            StorageRepo->>Store: Upload ảnh
            alt Upload và lấy URL thành công
                Store-->>StorageRepo: Download URL
                StorageRepo-->>Media: URL
                Media->>Chat: sendChatMessage ảnh và metadata
                Chat->>ChatRepo: sendMessage hoặc sendGroupMessage
                ChatRepo->>DB: Batch cập nhật chat và tin ảnh
                DB-->>ChatRepo: Kết quả ghi
            else Upload hoặc lấy URL thất bại
                StorageRepo-->>Media: Lỗi
                Media-->>User: Thông báo và cho thử lại nếu màn hình còn hoạt động
            end
        else Hủy chụp
            Media->>Media: Xóa ảnh tạm
        end
    else Từ chối quyền hoặc mở camera thất bại
        Media-->>User: Thông báo lỗi hoặc thiếu quyền
    end
```

</details>

Luồng áp dụng giới hạn upload dưới 50 MB và xóa một số tệp tạm. Storage và Firestore là hai bước tách biệt: nếu upload thành công nhưng ghi tin thất bại, object có thể còn lại; hiện có lựa chọn thử gửi lại khi màn hình còn hoạt động. Chưa có hàng đợi upload bền vững khi app đóng.

## 3. Trạng thái ghi âm

Đây là các trạng thái logic của luồng trong `ChatMediaController` và `VoiceRecorderManager`, không phải một `enum` riêng trong source. Khi bản ghi hợp lệ kết thúc, callback chuyển tệp cho luồng upload; người dùng có thể bắt đầu bản ghi khác trong khi upload đang xử lý.

![Trạng thái ghi âm](images/chat-multimedia-3.png)

<details>
<summary>Mã Mermaid</summary>

```mermaid
stateDiagram-v2
    state "Sẵn sàng" as Ready
    state "Đang ghi" as Recording

    [*] --> Ready
    Ready --> Recording : Có quyền micro và bắt đầu thành công
    Ready --> Ready : Từ chối quyền hoặc lỗi khởi tạo
    Recording --> Ready : Hủy hoặc màn chat onStop - xóa tệp
    Recording --> Ready : Dừng dưới 1 giây hoặc lỗi - xóa tệp
    Recording --> Ready : Gửi bản ghi hợp lệ - callback upload
    Recording --> Ready : Đạt 120 giây - tự dừng và callback upload
```

</details>

Luồng phát dùng `VoicePlayerManager`; khi màn hình chat `onStop`, controller hủy bản ghi đang thực hiện và dừng phát. Các trường hợp quyền, mạng, vòng đời và âm thanh thực tế vẫn cần được nghiệm thu trên thiết bị.

**Đối chiếu source:** [ChatActivity](../../app/src/main/java/com/group12/chatly/ui/chat/ChatActivity.java), [ChatMediaController](../../app/src/main/java/com/group12/chatly/ui/chat/ChatMediaController.java), [ChatRepository](../../app/src/main/java/com/group12/chatly/data/repository/ChatRepository.java), [StorageRepository](../../app/src/main/java/com/group12/chatly/data/repository/StorageRepository.java), [VoiceRecorderManager](../../app/src/main/java/com/group12/chatly/multimedia/voice/VoiceRecorderManager.java).
