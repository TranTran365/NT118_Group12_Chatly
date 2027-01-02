# Sơ đồ mã nguồn Chatly

Bộ sơ đồ dưới đây được đối chiếu với **source trong workspace ngày 28/12/2026**, bao gồm những thay đổi chưa commit. Mục đích là giúp đọc mã và chuẩn bị báo cáo; sơ đồ không phải bằng chứng rằng mọi tính năng đã được nghiệm thu trên Firebase hoặc thiết bị thật.

| Tài liệu | Các loại sơ đồ |
| --- | --- |
| [Kiến trúc](architecture.md) | Bối cảnh hệ thống, kiến trúc logic và quan hệ các lớp chính |
| [Chức năng và điều hướng](features.md) | Nhóm chức năng của người dùng và luồng chuyển màn hình |
| [Cơ sở dữ liệu](database.md) | Mô hình thực thể logic, cấu trúc Firestore/Storage và quy tắc truy cập |
| [Chat và multimedia](chat-multimedia.md) | Tuần tự gửi tin, chụp/gửi ảnh và trạng thái ghi âm |
| [Cuộc gọi](call.md) | Luồng nút gọi và trình tự cấp token tự động cho bản debug |

Mỗi sơ đồ có ảnh **PNG** được nhúng sẵn và nằm trong [thư mục images](images/), có thể chèn trực tiếp vào báo cáo. Mã **Mermaid** nằm trong mục “Mã Mermaid” bên dưới từng ảnh để nhóm chỉnh sửa; phần mã sẽ hiển thị thành sơ đồ nếu trình xem Markdown hỗ trợ Mermaid. Khi thay đổi sơ đồ, cần xuất lại ảnh PNG tương ứng để ảnh và mã khớp nhau.

**Cách đọc:** Mũi tên thể hiện tương tác hoặc dữ liệu theo từng sơ đồ, không nhất thiết là lời gọi đồng bộ. Các nhãn “debug”, “chưa nghiệm thu” và “khung” mô tả giới hạn hiện tại. Các quan hệ trong sơ đồ dữ liệu là quan hệ logic dựa trên UID/document ID, không phải khóa ngoại SQL.

Thông tin tiến độ và điều kiện demo xem tại [Timeline](../Timeline.md), [báo cáo multimedia](../Multimedia_Progress.md) và [hướng dẫn gọi demo](../Demo_Calls.md).
