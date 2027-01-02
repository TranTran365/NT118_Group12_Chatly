# Sơ đồ cuộc gọi ZEGOCLOUD

[← Danh mục sơ đồ](README.md)

## 1. Luồng nút gọi trong chat

![Luồng nút gọi trong chat](images/call-1.png)

<details>
<summary>Mã Mermaid</summary>

```mermaid
flowchart TD
    Tap["Người dùng chọn gọi thoại hoặc video"] --> Ready{"ZegoCallHelper đã khởi tạo?"}
    Ready -- "Chưa" --> Retry["Yêu cầu khởi tạo demo nếu có; báo chưa sẵn sàng"]
    Ready -- "Rồi" --> Permission{"Đã có quyền cần thiết?"}
    Permission -- "Chưa" --> Ask["Xin micro; thêm camera cho video"]
    Ask --> Granted{"Được cấp quyền?"}
    Granted -- "Không" --> Denied["Thông báo thiếu quyền"]
    Granted -- "Có" --> Send["ZegoCallHelper.startCall"]
    Permission -- "Có" --> Send
    Send --> Invite["SDK gửi lời mời và xử lý UI cuộc gọi"]
    Invite --> Result{"Lỗi gửi lời mời?"}
    Result -- "Có" --> Error["Thông báo gọi thất bại"]
    Result -- "Không ghi nhận lỗi gửi" --> Waiting["Chờ phía nhận và kết nối qua SDK"]
```

</details>

`isInitialized` phản ánh trạng thái khởi tạo của helper, không chứng minh token đã được ZEGOCLOUD chấp nhận hoặc phía nhận đã kết nối. Sơ đồ mô tả luồng gọi từ `ChatActivity`; danh bạ cũng có đường gọi qua helper. Cuộc gọi thật và nhận lời mời khi app đóng chưa được nghiệm thu.

## 2. Cấp và gia hạn token tự động cho demo debug

![Cấp và gia hạn token demo debug](images/call-2.png)

<details>
<summary>Mã Mermaid</summary>

```mermaid
sequenceDiagram
    actor Host as Người chạy demo
    participant Script as start-demo-calls.ps1
    participant App as Chatly debug
    participant Auth as Firebase Auth
    participant Broker as Token broker cục bộ
    participant Keys as Khóa công khai Google
    participant SDK as ZEGOCLOUD SDK

    Host->>Script: Cấu hình một lần và khởi động dịch vụ
    Script->>App: Ghép khóa và thiết lập adb reverse
    Script->>Broker: Chạy dịch vụ trên 127.0.0.1:8765
    App->>Auth: Lấy Firebase ID token cho user đang đăng nhập
    Auth-->>App: ID token, có thể từ cache
    App->>Broker: Yêu cầu mã hóa qua adb reverse
    opt Khi cần lấy hoặc làm mới khóa xác minh
        Broker->>Keys: Lấy chứng chỉ công khai
        Keys-->>Broker: Chứng chỉ
    end
    Broker->>Broker: Xác minh Firebase ID token và tạo token ZEGOCLOUD
    Broker-->>App: Trả token và hạn dùng trong phản hồi mã hóa
    App->>SDK: initWithToken hoặc renewToken
    Note over App,Broker: Tự thử lại khi lỗi và yêu cầu token mới trước khi hết hạn
```

</details>

- Sơ đồ này **chỉ áp dụng cho bản debug** sau khi script đã được cấu hình và thiết bị đã ghép nối. `DemoCallBootstrap` ở bản release là phần thay thế rỗng, không chạy dịch vụ token tự động.
- Firebase ID token được xác minh bởi broker; token ZEGOCLOUD được broker tạo cục bộ bằng cấu hình của dự án. Server Secret không được gửi cho app. Đây là công cụ demo cục bộ, không phải thiết kế backend production.
- Chưa có logic riêng trong source Chatly để xử lý cuộc gọi điện thoại thông thường chen ngang cuộc gọi ZEGOCLOUD. Không thể kết luận SDK không có xử lý mặc định; cần kiểm thử hành vi trên thiết bị thật.

**Đối chiếu source:** [ChatActivity](../../app/src/main/java/com/group12/chatly/ui/chat/ChatActivity.java), [ZegoCallHelper](../../app/src/main/java/com/group12/chatly/multimedia/call/ZegoCallHelper.java), [DemoCallBootstrap debug](../../app/src/debug/java/com/group12/chatly/multimedia/call/DemoCallBootstrap.java), [DemoCallBootstrap release](../../app/src/release/java/com/group12/chatly/multimedia/call/DemoCallBootstrap.java), [broker](../../scripts/zego-demo-server/server.cjs), [script ghép thiết bị](../../scripts/start-demo-calls.ps1).
