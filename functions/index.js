const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const admin = require("firebase-admin");

admin.initializeApp();

/**
 * Cloud Function triggered whenever a new message document is created in:
 * chats/{chatId}/messages/{messageId}
 *
 * Automatically dispatches FCM Push Notifications to all participants except the sender.
 */
exports.onChatMessageCreated = onDocumentCreated("chats/{chatId}/messages/{messageId}", async (event) => {
  try {
    const snapshot = event.data;
    if (!snapshot) {
      console.log("No data associated with the event.");
      return;
    }

    const message = snapshot.data();
    if (!message) {
      console.log("Empty message payload.");
      return;
    }

    const chatId = event.params.chatId;
    const messageId = event.params.messageId;
    const senderId = message.senderId;
    const senderName = message.senderName || "Người dùng Chatly";
    const type = message.type || "TEXT";
    const content = message.content || "";

    // Đọc thông tin phòng chat cha để lấy danh sách thành viên và tên nhóm (nếu là GROUP)
    const chatDoc = await admin.firestore().collection("chats").doc(chatId).get();
    if (!chatDoc.exists) {
      console.log(`Chat room ${chatId} does not exist.`);
      return;
    }

    const chatData = chatDoc.data() || {};
    const participants = Array.isArray(chatData.participants) ? chatData.participants : [];
    const isGroup = chatData.type === "GROUP";
    const groupName = chatData.name || "Nhóm Chatly";

    // Lọc ra các thành viên nhận thông báo (tất cả ngoại trừ chính người gửi)
    const recipientIds = participants.filter((uid) => uid && uid !== senderId);
    if (recipientIds.length === 0) {
      console.log("No recipients found for this message.");
      return;
    }

    // Xác định tiêu đề hiển thị
    const notificationTitle = isGroup ? `${senderName} • ${groupName}` : senderName;

    // Xác định nội dung tóm tắt hiển thị theo loại tin nhắn
    let notificationBody = content;
    switch (type) {
      case "IMAGE":
        notificationBody = "📷 [Hình ảnh]";
        break;
      case "VOICE":
        notificationBody = "🎙️ [Tin nhắn thoại]";
        break;
      case "VIDEO":
        notificationBody = "🎥 [Video]";
        break;
      case "LOCATION":
        notificationBody = "📍 [Vị trí]";
        break;
      case "FILE": {
        const fileName = (message.fileMetaData && message.fileMetaData.fileName) ? message.fileMetaData.fileName : "Tệp tin";
        notificationBody = `📎 [Tệp đính kèm] ${fileName}`;
        break;
      }
      default:
        notificationBody = content || "Đã gửi một tin nhắn.";
        break;
    }

    // Truy vấn collection 'users' để lấy FCM Token hợp lệ của từng người nhận
    const userDocs = await Promise.all(
      recipientIds.map((uid) => admin.firestore().collection("users").doc(uid).get())
    );

    const tokens = [];
    userDocs.forEach((doc) => {
      if (doc.exists) {
        const u = doc.data();
        if (u && u.notificationsEnabled !== false &&
            typeof u.fcmToken === "string" && u.fcmToken.trim().length > 0) {
          tokens.push(u.fcmToken.trim());
        }
      }
    });

    if (tokens.length === 0) {
      console.log("No valid FCM tokens found for recipients.");
      return;
    }

    // Chuẩn bị payload thông báo khớp với ChatlyMessagingService trên Android
    const payload = {
      tokens: tokens,
      notification: {
        title: notificationTitle,
        body: notificationBody
      },
      data: {
        chatId: String(chatId),
        messageId: String(messageId),
        senderId: String(senderId),
        senderName: String(senderName),
        type: String(type),
        title: String(notificationTitle),
        body: String(notificationBody)
      },
      android: {
        priority: "high",
        notification: {
          channelId: "chatly_messages_channel",
          sound: "default",
          priority: "high",
          clickAction: "FLUTTER_NOTIFICATION_CLICK"
        }
      }
    };

    const response = await admin.messaging().sendEachForMulticast(payload);
    console.log(`FCM Multicast sent: ${response.successCount} succeeded, ${response.failureCount} failed.`);
  } catch (error) {
    console.error("Error in onChatMessageCreated function:", error);
  }
});
