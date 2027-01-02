# 📋 Kế Hoạch Triển Khai Kỹ Thuật Chi Tiết - Thành Viên 3 (Multimedia Lead)

> **Dự án:** Chatly - Ứng dụng Giao tiếp Trực tuyến Đa phương tiện  
> **Môn học:** Phát triển ứng dụng trên thiết bị di động (NT118) - Nhóm 12  
> **Phụ trách:** Thành viên 3 (**Multimedia Lead**)  
> **Nền tảng:** Java Android (Min SDK 26 - Target SDK 36), Firebase, ZegoCloud UIKit, Google Maps SDK

> **Trạng thái mới nhất 14/12/2026:** Xem [báo cáo tiến độ multimedia](Multimedia_Progress.md) và [kịch bản demo](Demo_Script.md). Các mốc lịch sử bên dưới không phản ánh toàn bộ source hiện tại.

---

## 1. Vai trò & Phạm vi Công việc (Scope of Work)

Thành viên 3 chịu trách nhiệm toàn bộ các tính năng liên quan đến **Đa phương tiện (Multimedia)**, **Tương tác phần cứng & Ngoại vi (Hardware / Sensors)**, **Quyền hạn (Permissions)** và **Hệ thống Cuộc gọi thời gian thực (Call RTC)**:

1. **Quản lý Quyền truy cập (Runtime Permissions):** Xử lý luồng xin quyền thông minh cho Camera, Micro, Vị trí và Bộ nhớ (tương thích Android 7.0 đến Android 14).
2. **Hình ảnh & Media:** Đã nối Photo Picker, camera, nén ảnh, upload và viewer vào chat; cần kiểm thử thiết bị.
3. **Tin nhắn thoại (Voice Message):** Đã nối recorder/player (`.m4a`/`AAC`), upload và message; cần kiểm thử thiết bị.
4. **Chia sẻ Vị trí (Location Sharing):** Đã nối lấy, xác nhận, gửi và mở tọa độ; cần kiểm thử và cấu hình Maps nếu dùng viewer nội bộ.
5. **Hệ thống Gọi Audio / Video Call:** Đã nối lời mời và dịch vụ token cục bộ tự gia hạn cho bản debug; vẫn cần backend production, nhận cuộc gọi khi app đóng và kiểm thử thực tế.
6. **Tối ưu hóa & Quản lý Bộ nhớ đệm (Cache Management):** Dọn dẹp tệp ghi âm/ảnh tạm, ngăn ngừa rò rỉ bộ nhớ (Memory Leak) khi gọi video/xem media.

---

## 2. Công nghệ & Thư viện Lựa chọn (Tech Stack)

```mermaid
graph TD
    M3[Thành viên 3: Multimedia Lead] --> PERM[Permission Management]
    M3 --> MEDIA[Media & Image Processing]
    M3 --> VOICE[Voice Messaging]
    M3 --> MAPS[Location Services]
    M3 --> CALL[Audio / Video Call RTC]

    PERM --> P1[AndroidX ActivityResultContracts]
    PERM --> P2[Custom PermissionHelper]

    MEDIA --> M1[Android Photo Picker API]
    MEDIA --> M2[Glide / Compressor]
    MEDIA --> M3[CameraX / Gallery Intent]

    VOICE --> V1[MediaRecorder - AAC/M4A]
    VOICE --> V2[MediaPlayer / Visualizer]

    MAPS --> L1[FusedLocationProviderClient]
    MAPS --> L2[Google Maps SDK Android]

    CALL --> C1[ZegoCloud Call UIKit for Android]
    CALL --> C2[Zego Express Engine Java]
```

* **Gọi Audio/Video:** `com.github.ZEGOCLOUD:zego_uikit_prebuilt_call_android:+` (ZegoCloud UIKit).
* **Location & Map:** `com.google.android.gms:play-services-location:21.2.0` & `com.google.android.gms:play-services-maps:18.2.0`.
* **Ảnh & Bộ nhớ đệm:** `com.github.bumptech.glide:glide:4.16.0`, Photo Picker API (`ActivityResultContracts.PickVisualMedia`).
* **Audio Voice:** Android SDK `MediaRecorder` & `MediaPlayer` (định dạng `MPEG_4` / `AUDIO_ENCODER_AAC`).
* **Nén ảnh:** `id.zelory:compressor:3.0.1` hoặc custom Bitmap compression.

---

## 3. Lộ trình Thực hiện Chi tiết theo 8 Tuần (Milestones)

> **Cập nhật trạng thái: 02/11/2026.** `[x]` chỉ dùng cho phần đã có mã nguồn tương ứng. `🟡` là helper/khung chưa tích hợp end-to-end; `⏳` là chưa triển khai hoặc chưa được kiểm thử thực tế.

### **Tuần 1: Khởi Tạo & Cấu Hình Môi Trường Multimedia**
* 🟡 Có ZegoCloud helper/config, nhưng AppID/AppSign trong source vẫn là giá trị mẫu; chưa xác nhận cuộc gọi thật.
* 🟡 Manifest đã khai báo Google Maps metadata, nhưng API key vẫn là placeholder; chưa xác nhận Maps API trên thiết bị.
* ✅ Thêm các dependency vào `app/build.gradle` (ZegoCloud, Play Services Location, Maps SDK, Glide, PhotoView, Emoji2).
* ✅ Khai báo permissions trong `AndroidManifest.xml`:
  * `RECORD_AUDIO`, `CAMERA`, `MODIFY_AUDIO_SETTINGS`
  * `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`
  * `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, `READ_MEDIA_AUDIO` (Android 13+)
* ✅ Viết lớp tiện ích `PermissionHelper.java` để kiểm tra quyền; luồng xin quyền cần được tích hợp vào từng màn hình sử dụng phần cứng.

---

### **Tuần 2 & 3: Increment 1 - Hỗ Trợ Avatar, Sticker & Xử Lý Ảnh Cơ Bản**
* ✅ **Avatar Picker:** Có phương thức chọn ảnh bằng Photo Picker (`MediaPickerHelper.java`); chưa upload profile.
* ✅ **Nén ảnh:** Có `ImageUtils.java` / `ImageCompressor.java`; chưa nối vào upload Firebase Storage.
* 🟡 **Sticker / Emoji:** Có `EmojiHelper.java`/EmojiCompat; Chat Input bar chưa có vì ChatActivity chưa triển khai.
* ⏳ Chưa có luồng upload avatar lên Firebase Storage path: `/users/{userId}/avatar.jpg`.

---

### **Tuần 4 & 5: Increment 2 (Trọng Tâm) - Đa Phương Tiện Toàn Diện**

#### **1. Module Gửi Hình Ảnh & Video (Media Sharing)**
* ✅ Có `ActivityResultContracts.PickMultipleVisualMedia` trong `MediaPickerHelper.java`; chưa gửi kết quả vào chat.
* ✅ Có đọc metadata tệp trong `FileUtils.java`.
* 🟡 Có tạo URI an toàn qua `FileProvider`; luồng Camera/CameraX hoàn chỉnh chưa có.
* ✅ Có `MediaViewerActivity` cho ảnh/video; chưa được gọi từ message UI.

#### **2. Module Tin Nhắn Thoại (Voice Messaging)**
* ✅ Xây dựng `VoiceRecorderManager.java`:
  * Thiết lập audio source: `MediaRecorder.AudioSource.MIC`.
  * Output format: `MediaRecorder.OutputFormat.MPEG_4`.
  * Audio Encoder: `MediaRecorder.AudioEncoder.AAC`, Sample Rate 44100Hz, Bitrate 128kbps.
  * Xuất file tạm `.m4a` vào `context.getCacheDir()`.
* 🟡 Có API xử lý thời lượng tối thiểu/tối đa, hủy và polling amplitude; Hold/Slide UI chưa được nối.
* ✅ Xây dựng `VoicePlayerManager.java`:
  * Quản lý `MediaPlayer` phát file âm thanh từ URL hoặc file cục bộ.
  * Cập nhật thanh tiến trình (Seekbar/Waveform) thời gian thực theo tiến độ phát `getCurrentPosition()`.
  * Tự động dừng phát voice cũ khi bấm nghe voice mới hoặc khi thoát màn hình.

#### **3. Module Chia Sẻ Vị Trí (Location Sharing)**
* ✅ Xây dựng `LocationHelper.java`:
  * Kiểm tra GPS đã bật chưa (`LocationManager.isProviderEnabled`).
  * Sử dụng `FusedLocationProviderClient.getCurrentLocation()` để lấy vị trí `Latitude`, `Longitude` với độ chính xác cao (`PRIORITY_HIGH_ACCURACY`).
* 🟡 Tích hợp Google Maps Preview:
  * Hiển thị thumbnail bản đồ tĩnh hoặc MapView mini trong tin nhắn chat.
  * Bấm vào tin nhắn vị trí -> mở màn hình `LocationViewerActivity` (hiển thị Google Maps với Marker và nút mở điều hướng Google Maps).

---

### **Tuần 6: Increment 3 (Trọng Tâm) - Tích Hợp Cuộc Gọi ZegoCloud (Call System)**

#### **1. Cấu hình & Tích hợp ZegoCloud Call Kit**
* 🟡 Có `ZegoCallHelper` và method khởi tạo service; chưa xác nhận khởi tạo với credential thật sau đăng nhập.
* ⏳ Chưa có `ChatActivity` và nút gọi thoại/video tích hợp vào luồng chat.
* 🟡 Helper có method cấu hình `ZegoSendCallInvitationButton`; chưa có màn hình sử dụng thực tế.
* ⏳ Chưa có luồng kiểm thử incoming call/notification end-to-end.

#### **2. Tùy biến Giao diện & Điều khiển Cuộc gọi (Call Controls)**
* ⏳ Chưa tích hợp/kiểm thử các nút điều khiển cuộc gọi trong UI.
* ⏳ Chưa có call log trong phòng chat và chưa có ChatRepository để ghi log.
* 🟡 Zego helper có uninitialize; cần kiểm thử lifecycle Camera/Micro trên thiết bị thật.

---

### **Tuần 7 & 8: Hoàn Thiện, Tối Ưu Bộ Nhớ & Đóng Gói QC**
* 🟡 **Quản lý Bộ nhớ đệm:** Có `FileUtils.cleanupOldTempFiles` và dọn cache khi app khởi động; chưa nối với callback upload vì Storage upload chưa có.
* ⏳ **Kiểm thử Quyền hạn:** Có helper; chưa có bằng chứng kiểm thử đầy đủ trên thiết bị với Permission Denied/Don't Ask Again.
* ⏳ **Kiểm thử Ngoại lệ mạng & Phần cứng:**
  * Test mất kết nối mạng giữa chừng khi đang upload ảnh/voice.
  * Test khi có cuộc gọi điện thoại SIM (GSM) chen ngang lúc đang gọi ZegoCloud.
* 🟡 Debug APK đã build thành công; release/device verification và tài liệu nghiệm thu chưa hoàn tất.

---

## 4. Đặc Tả Kỹ Thuật & Cấu Trúc File Code Phụ Trách

```
com.group12.chatly/
├── utils/
│   ├── PermissionHelper.java        # Quản lý xin và kiểm tra runtime permissions
│   ├── FileUtils.java               # Đọc metadata, chuyển URI sang File path, dọn dẹp cache
│   └── ImageCompressor.java         # Nén và resize ảnh bitmap
├── multimedia/
│   ├── voice/
│   │   ├── VoiceRecorderManager.java # Logic khởi tạo MediaRecorder, max duration, cancel
│   │   └── VoicePlayerManager.java   # Logic phát audio, callback tiến độ phát (Seekbar)
│   ├── location/
│   │   └── LocationHelper.java      # Lấy tọa độ GPS qua FusedLocationProviderClient
│   └── call/
│       └── ZegoCallHelper.java       # Khởi tạo Zego SDK, setup call buttons & listeners
└── ui/
    └── media/
        ├── MediaViewerActivity.java  # Xem ảnh zoom / Xem video full-screen
        └── LocationViewerActivity.java # Xem bản đồ Google Maps tương tác
```

---

## 5. Mẫu Mã Logic Cốt Lõi (Reference Implementation)

### 5.1. `PermissionHelper.java` (Chuẩn Android 14)
```java
public class PermissionHelper {
    public static final String[] LOCATION_PERMISSIONS = {
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION
    };

    public static final String[] AUDIO_PERMISSIONS = {
        Manifest.permission.RECORD_AUDIO
    };

    public static final String[] CALL_PERMISSIONS = {
        Manifest.permission.CAMERA,
        Manifest.permission.RECORD_AUDIO
    };

    public static boolean hasPermissions(Context context, String... permissions) {
        if (context == null || permissions == null) return false;
        for (String permission : permissions) {
            if (ContextCompat.checkSelfPermission(context, permission) 
                    != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }
        return true;
    }
}
```

### 5.2. `VoiceRecorderManager.java` (Thu âm chuẩn M4A/AAC)
```java
public class VoiceRecorderManager {
    private MediaRecorder recorder;
    private String outputFilePath;
    private boolean isRecording = false;

    public void startRecording(Context context) throws IOException {
        File cacheFile = new File(context.getCacheDir(), "voice_" + System.currentTimeMillis() + ".m4a");
        outputFilePath = cacheFile.getAbsolutePath();

        recorder = new MediaRecorder();
        recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
        recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
        recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
        recorder.setAudioEncodingBitRate(128000);
        recorder.setAudioSamplingRate(44100);
        recorder.setOutputFile(outputFilePath);

        recorder.prepare();
        recorder.start();
        isRecording = true;
    }

    public String stopRecording() {
        if (isRecording && recorder != null) {
            try {
                recorder.stop();
            } catch (RuntimeException e) {
                // Handle rapid tap / short recording
            }
            recorder.release();
            recorder = null;
            isRecording = false;
            return outputFilePath;
        }
        return null;
    }

    public void cancelRecording() {
        if (isRecording && recorder != null) {
            try {
                recorder.stop();
            } catch (Exception ignored) {}
            recorder.release();
            recorder = null;
            isRecording = false;
        }
        if (outputFilePath != null) {
            new File(outputFilePath).delete();
            outputFilePath = null;
        }
    }
}
```

### 5.3. Khởi tạo ZegoCloud Call Kit (`ChatlyApp.java` / `MainActivity.java`)
```java
public class ZegoCallHelper {
    public static final long APP_ID = 123456789L; // Thay bằng AppID ZegoCloud
    public static final String APP_SIGN = "your_zego_app_sign"; // Thay bằng AppSign ZegoCloud

    public static void initZegoCallService(Application application, String userId, String userName) {
        ZegoUIKitPrebuiltCallInvitationConfig callInvitationConfig = new ZegoUIKitPrebuiltCallInvitationConfig();
        
        ZegoUIKitPrebuiltCallService.init(application, APP_ID, APP_SIGN, userId, userName, callInvitationConfig);
    }

    public static void uninitZegoCallService() {
        ZegoUIKitPrebuiltCallService.unInit();
    }
}
```

---

## 6. Tiêu Chuẩn Nghiệm Thu Tính Năng (Definition of Done - DoD)

> Đây là tiêu chí nghiệm thu mục tiêu, không phải danh sách tính năng đã hoàn thành. Mỗi mục chỉ chuyển sang ✅ sau khi được kiểm thử end-to-end trên thiết bị thật.

| STT | Tính năng | Tiêu chí đạt chuẩn nghiệm thu |
| :---: | :--- | :--- |
| 1 | **Chọn & Gửi Media** | Chọn được ảnh/video qua Photo Picker mà không crash; tệp được nén hợp lý trước khi đẩy lên Firebase Storage; gửi URL vào message. |
| 2 | **Tin nhắn thoại** | Thu âm tối thiểu 1s đến tối đa 2 phút; có thể hủy bằng thao tác vuốt; phát lại âm thanh rõ nét kèm seekbar/sóng âm. |
| 3 | **Chia sẻ vị trí** | Lấy được tọa độ GPS hiện tại chính xác (< 20m); hiển thị pin trên Google Maps; bấm vào xem chi tiết toàn màn hình. |
| 4 | **Cuộc gọi ZegoCloud** | Kết nối cuộc gọi thoại và video 1-1 thành công; âm thanh và hình ảnh rõ ràng; đổi được camera trước/sau; tự động ngắt kết nối an toàn. |
| 5 | **Runtime Permissions** | Kiểm tra quyền trước mọi tác vụ phần cứng; ứng dụng không bao giờ bị crash do lỗi `SecurityException`. |
| 6 | **Tối ưu Cache & Code** | Tệp tạm thời trong `cacheDir` được dọn sạch; không rò rỉ bộ nhớ; mã nguồn có comment đầy đủ và tuân thủ Git Flow. |
