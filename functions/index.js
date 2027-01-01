const {onDocumentCreated} = require("firebase-functions/v2/firestore");
const {initializeApp} = require("firebase-admin/app");
const {getFirestore} = require("firebase-admin/firestore");
const {getMessaging} = require("firebase-admin/messaging");
initializeApp();

exports.onNewMessage = onDocumentCreated(
    {document: "chats/{chatId}/messages/{id}", region: "asia-southeast1"},
    async (event) => {
      const msg = event.data.data();
      if (msg.type === "SYSTEM") return;

      const {chatId} = event.params;
      const db = getFirestore();
      const chat = await db.doc(`chats/${chatId}`).get();
      const sender = await db.doc(`users/${msg.senderId}`).get();
      const senderName = sender.get("displayName") || "Chatly";
      const text = msg.type === "TEXT" ?
        String(msg.content).slice(0, 200) : `[${msg.type}]`;

      const group = chat.get("type") === "GROUP";
      const title = group ? chat.get("name") || "Group" : senderName;
      const body = group ? `${senderName}: ${text}` : text;

      const targets = (chat.get("participants") || [])
          .filter((u) => u !== msg.senderId);
      for (const uid of targets) {
        const token = (await db.doc(`users/${uid}`).get()).get("fcmToken");
        if (!token) continue;
        await getMessaging().send({
          token,
          data: {title, body, chatId, senderId: msg.senderId, senderName},
          android: {priority: "high"},
        }).catch(console.error);
      }
    });