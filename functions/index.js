const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const admin = require("firebase-admin");

admin.initializeApp();

/**
 * Cloud Function triggered whenever a new message document is created in:
 * chats/{chatId}/messages/{messageId}
 *
 * Automatically dispatches FCM Push Notifications to all participants except the sender.
 */
exports.onChatMessageCreated = onDocumentCreated(
  { retry: true },
  "chats/{chatId}/messages/{messageId}",
  async (event) => {
  const db = admin.firestore();
  const deliveryRef = db.collection("notificationDispatches").doc(event.id);
  const claimed = await db.runTransaction(async (transaction) => {
    const current = await transaction.get(deliveryRef);
    if (current.exists && current.data().status === "sent") return false;
    const now = Date.now();
    const leaseUntil = current.exists && current.data().leaseUntil
      ? current.data().leaseUntil.toMillis() : 0;
    if (current.exists && current.data().status === "processing" && leaseUntil > now) return false;
    transaction.set(deliveryRef, {
      status: "processing",
      leaseUntil: admin.firestore.Timestamp.fromMillis(now + 120000),
      updatedAt: admin.firestore.FieldValue.serverTimestamp()
    }, { merge: true });
    return true;
  });
  if (!claimed) return;

  try {
    const snapshot = event.data;
    if (!snapshot) {
      console.log("No data associated with the event.");
      await deliveryRef.set({ status: "sent", reason: "empty_event" }, { merge: true });
      return;
    }

    const message = snapshot.data();
    if (!message) {
      console.log("Empty message payload.");
      await deliveryRef.set({ status: "sent", reason: "empty_message" }, { merge: true });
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
      await deliveryRef.set({ status: "sent", reason: "missing_chat" }, { merge: true });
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
      await deliveryRef.set({ status: "sent", reason: "no_recipients" }, { merge: true });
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
    const userDocs = await Promise.all(recipientIds.map(async (uid) => {
      const userRef = db.collection("users").doc(uid);
      const [profile, devices] = await Promise.all([
        userRef.get(),
        userRef.collection("devices").get()
      ]);
      return { uid, profile, devices };
    }));

    const tokens = [];
    const tokenOwners = [];
    userDocs.forEach(({ uid, profile, devices }) => {
      const user = profile.exists ? profile.data() : null;
      if (!user || user.notificationsEnabled === false) return;
      devices.forEach((device) => {
        const token = device.data().fcmToken;
        if (typeof token === "string" && token.trim().length > 0) {
          tokens.push(token.trim());
          tokenOwners.push({ uid, deviceId: device.id });
        }
      });

      // Transitional support until the one-time legacy-token migration is run.
      if (typeof user.fcmToken === "string" && user.fcmToken.trim().length > 0) {
        tokens.push(user.fcmToken.trim());
        tokenOwners.push({ uid, deviceId: null });
      }
    });

    if (tokens.length === 0) {
      console.log("No valid FCM tokens found for recipients.");
      await deliveryRef.set({ status: "sent", reason: "no_tokens" }, { merge: true });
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
        chatType: isGroup ? "GROUP" : "DIRECT",
        groupName: isGroup ? String(groupName) : "",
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
          clickAction: "com.group12.chatly.OPEN_NOTIFICATION"
        }
      }
    };

    let successCount = 0;
    let failureCount = 0;
    const invalidTokenDeletes = [];
    for (let offset = 0; offset < tokens.length; offset += 500) {
      const tokenChunk = tokens.slice(offset, offset + 500);
      const ownerChunk = tokenOwners.slice(offset, offset + 500);
      const chunkPayload = { ...payload, tokens: tokenChunk };
      const response = await admin.messaging().sendEachForMulticast(chunkPayload);
      successCount += response.successCount;
      failureCount += response.failureCount;
      response.responses.forEach((result, index) => {
        if (!result.success && result.error && ownerChunk[index]) {
          const code = result.error.code;
          if (code === "messaging/registration-token-not-registered" ||
              code === "messaging/invalid-registration-token") {
            const owner = ownerChunk[index];
            if (owner.deviceId) {
              invalidTokenDeletes.push(
                db.collection("users").doc(owner.uid).collection("devices")
                  .doc(owner.deviceId).delete()
              );
            } else {
              invalidTokenDeletes.push(
                db.collection("users").doc(owner.uid)
                  .update({ fcmToken: admin.firestore.FieldValue.delete() })
              );
            }
          }
        }
      });
    }
    await Promise.allSettled(invalidTokenDeletes);
    console.log(`FCM multicast sent: ${successCount} succeeded, ${failureCount} failed.`);
    if (tokens.length > 0 && successCount === 0 && failureCount > 0) {
      throw new Error("FCM delivery failed for every recipient token.");
    }
    await deliveryRef.set({
      status: "sent",
      messageId: String(messageId),
      successCount,
      failureCount,
      updatedAt: admin.firestore.FieldValue.serverTimestamp()
    }, { merge: true });
  } catch (error) {
    await deliveryRef.set({
      status: "failed",
      error: String(error && error.message ? error.message : error),
      updatedAt: admin.firestore.FieldValue.serverTimestamp()
    }, { merge: true });
    console.error("Error in onChatMessageCreated function:", error);
    throw error;
  }
});

/**
 * Cloud Function triggered when a new call_rooms document is created.
 * Sends a high-priority FCM push notification to the receiver when status is RINGING.
 */
exports.onCallRoomCreated = onDocumentCreated(
  { retry: true },
  "call_rooms/{callId}",
  async (event) => {
  const deliveryRef = admin.firestore().collection("notificationDispatches").doc(`call_${event.id}`);
  try {
    const snapshot = event.data;
    if (!snapshot) return;

    const room = snapshot.data();
    if (!room || room.callStatus !== "RINGING") return;

    const callRoomId = room.callRoomId || event.params.callId;
    const callerId = room.callerId || "";
    const callerName = room.callerName || "Chatly User";
    const receiverId = room.receiverId;
    const callType = room.callType === "VIDEO" ? "VIDEO" : "VOICE";

    if (!receiverId || receiverId === callerId) return;

    const userRef = admin.firestore().collection("users").doc(receiverId);
    const [userDoc, deviceDocs] = await Promise.all([
      userRef.get(),
      userRef.collection("devices").get()
    ]);
    if (!userDoc.exists) return;

    const u = userDoc.data();
    if (!u || u.notificationsEnabled === false) return;
    const recipients = [];
    deviceDocs.forEach((device) => {
      const token = device.data().fcmToken;
      if (typeof token === "string" && token.trim().length > 0) {
        recipients.push({ token: token.trim(), deviceId: device.id });
      }
    });
    if (typeof u.fcmToken === "string" && u.fcmToken.trim().length > 0) {
      recipients.push({ token: u.fcmToken.trim(), deviceId: null });
    }
    if (recipients.length === 0) return;

    const title = callType === "VIDEO" ? `${callerName} (Video Call)` : `${callerName} (Voice Call)`;
    const body = callType === "VIDEO" ? "Cuộc gọi video đến..." : "Cuộc gọi thoại đến...";

    const claimed = await admin.firestore().runTransaction(async (transaction) => {
      const current = await transaction.get(deliveryRef);
      if (current.exists && current.data().status === "sent") return false;
      const leaseUntil = current.exists && current.data().leaseUntil
        ? current.data().leaseUntil.toMillis() : 0;
      if (current.exists && current.data().status === "processing" && leaseUntil > Date.now()) return false;
      transaction.set(deliveryRef, {
        status: "processing",
        leaseUntil: admin.firestore.Timestamp.fromMillis(Date.now() + 120000),
        updatedAt: admin.firestore.FieldValue.serverTimestamp()
      }, { merge: true });
      return true;
    });
    if (!claimed) return;

    let successCount = 0;
    let failureCount = 0;
    const invalidTokenDeletes = [];
    for (let offset = 0; offset < recipients.length; offset += 500) {
      const chunk = recipients.slice(offset, offset + 500);
      const response = await admin.messaging().sendEachForMulticast({
        tokens: chunk.map((recipient) => recipient.token),
        notification: { title, body },
        data: {
          type: callType === "VIDEO" ? "CALL_VIDEO" : "CALL_VOICE",
          callRoomId: String(callRoomId),
          callerId: String(callerId),
          callerName: String(callerName),
          callType: String(callType),
          title,
          body
        },
        android: {
          priority: "high",
          notification: {
            channelId: "chatly_messages_channel",
            sound: "default",
            priority: "high"
          }
        }
      });
      successCount += response.successCount;
      failureCount += response.failureCount;
      response.responses.forEach((result, index) => {
        if (!result.success && result.error && chunk[index]) {
          const code = result.error.code;
          if (code === "messaging/registration-token-not-registered" ||
              code === "messaging/invalid-registration-token") {
            const recipient = chunk[index];
            if (recipient.deviceId) {
              invalidTokenDeletes.push(
                userRef.collection("devices").doc(recipient.deviceId).delete()
              );
            } else {
              invalidTokenDeletes.push(userRef.update({
                fcmToken: admin.firestore.FieldValue.delete()
              }));
            }
          }
        }
      });
    }
    await Promise.allSettled(invalidTokenDeletes);
    if (successCount === 0 && failureCount > 0) {
      throw new Error("Call invitation FCM delivery failed for every device.");
    }
    await deliveryRef.set({ status: "sent", updatedAt: admin.firestore.FieldValue.serverTimestamp() }, { merge: true });
  } catch (error) {
    await deliveryRef.set({
      status: "failed",
      error: String(error && error.message ? error.message : error),
      updatedAt: admin.firestore.FieldValue.serverTimestamp()
    }, { merge: true });
    console.error("Error in onCallRoomCreated function:", error);
    throw error;
  }
});
