const { before, beforeEach, after, test } = require('node:test');
const fs = require('node:fs');
const path = require('node:path');
const { initializeTestEnvironment, assertFails, assertSucceeds } = require('@firebase/rules-unit-testing');
const { doc, getDoc, setDoc, updateDoc, deleteDoc, collection, getDocs, query, where,
  runTransaction, writeBatch, serverTimestamp, increment, arrayUnion, deleteField } = require('firebase/firestore');
const { ref, uploadBytes, getBytes, deleteObject } = require('firebase/storage');

// Never run these tests against the team's real Firebase project.
if (!process.env.FIRESTORE_EMULATOR_HOST || !process.env.FIREBASE_STORAGE_EMULATOR_HOST) {
  throw new Error('Both Firebase emulators must be running. Use npm test with project demo-chatly.');
}

let env;
const projectId = 'demo-chatly';
const chatId = 'direct_alice_bob';
const chat = { chatId, type: 'DIRECT', participants: ['alice', 'bob'] };
const friendId = 'alice_bob';
const friend = { friendshipId: friendId, requesterId: 'alice', receiverId: 'bob',
  status: 'PENDING', createdAt: new Date(), updatedAt: new Date() };
const message = { chatId, senderId: 'alice', receiverId: 'bob', type: 'TEXT',
  content: 'Hello', deleted: false, reactions: {}, readBy: ['alice'], createdAt: new Date() };
const db = (uid) => env.authenticatedContext(uid).firestore();
const bucket = (uid) => env.authenticatedContext(uid).storage();
const chatRef = (uid) => doc(db(uid), 'chats', chatId);
const messageRef = (uid) => doc(db(uid), 'chats', chatId, 'messages', 'm1');

before(async () => {
  env = await initializeTestEnvironment({
    projectId,
    firestore: { rules: fs.readFileSync(path.resolve(__dirname, '../../firestore.rules'), 'utf8') },
    storage: { rules: fs.readFileSync(path.resolve(__dirname, '../../storage.rules'), 'utf8') },
  });
});
beforeEach(async () => {
  await env.clearFirestore();
  await env.clearStorage();
});
after(async () => { if (env) await env.cleanup(); });

test('direct chat can be initialized once and accessed only by its participants', async () => {
  const alice = db('alice');
  const refAlice = doc(alice, 'chats', chatId);
  await assertSucceeds(runTransaction(alice, async (transaction) => {
    const original = await transaction.get(refAlice);
    if (!original.exists()) transaction.set(refAlice, chat);
  }));
  await assertSucceeds(getDoc(chatRef('bob')));
  await assertFails(getDoc(chatRef('charlie')));
  await assertSucceeds(getDocs(query(collection(db('alice'), 'chats'), where('participants', 'array-contains', 'alice'))));
  await assertFails(getDocs(collection(db('alice'), 'chats')));
  await assertFails(updateDoc(chatRef('alice'), { participants: ['alice', 'charlie'] }));
  await assertFails(setDoc(doc(db('charlie'), 'chats', 'direct_alice_bob'), chat));
});

test('group chat and attachments are accessible only to its fixed members', async () => {
  const groupId = 'group_test123';
  const group = { chatId: groupId, type: 'GROUP', name: 'Demo team',
    participants: ['alice', 'bob', 'carol'], adminIds: ['alice'] };
  const groupRef = (uid) => doc(db(uid), 'chats', groupId);
  await assertFails(setDoc(groupRef('outsider'), group));
  await assertSucceeds(setDoc(groupRef('alice'), group));
  await assertSucceeds(getDoc(groupRef('carol')));
  await assertFails(getDoc(groupRef('outsider')));
  await assertFails(updateDoc(groupRef('alice'), { participants: ['alice', 'bob', 'outsider'] }));
  await assertFails(updateDoc(groupRef('bob'), { adminIds: ['bob'] }));
  const bob = db('bob');
  const batch = writeBatch(bob);
  batch.set(doc(bob, 'chats', groupId), {
    type: 'GROUP', participants: group.participants,
    lastMessage: { messageId: 'group-message', senderId: 'bob', text: 'Hello team', timestamp: serverTimestamp() },
    unreadCount: { alice: increment(1), bob: 0, carol: increment(1) },
    lastReadAt: { bob: serverTimestamp() }, updatedAt: serverTimestamp(),
  }, { merge: true });
  batch.set(doc(bob, 'chats', groupId, 'messages', 'group-message'), {
    ...message, chatId: groupId, senderId: 'bob', receiverId: null, readBy: ['bob'],
  });
  await assertSucceeds(batch.commit());
  if ((await getDoc(groupRef('carol'))).data().unreadCount.carol !== 1) {
    throw new Error('Group recipient unread count was not updated');
  }
  await assertFails(setDoc(doc(db('outsider'), 'chats', groupId, 'messages', 'bad'), {
    ...message, chatId: groupId, senderId: 'outsider',
  }));
  const file = `chats/${groupId}/image/group.jpg`;
  await assertSucceeds(uploadBytes(ref(bucket('bob'), file), new Uint8Array([1, 2]), { contentType: 'image/jpeg' }));
  await assertSucceeds(getBytes(ref(bucket('carol'), file)));
  await assertFails(getBytes(ref(bucket('outsider'), file)));
  await assertFails(setDoc(doc(db('alice'), 'chats', 'group_bad'), {
    ...group, chatId: 'group_bad', participants: ['alice', 'bob', 'bob'],
  }));
});

test('message batch, read receipts, reactions and recall respect ownership', async () => {
  await env.withSecurityRulesDisabled(async (ctx) => setDoc(doc(ctx.firestore(), 'chats', chatId), chat));
  const alice = db('alice');
  const batch = writeBatch(alice);
  batch.set(doc(alice, 'chats', chatId), {
    type: 'DIRECT', participants: ['alice', 'bob'],
    lastMessage: { senderId: 'alice', text: 'Hello', timestamp: serverTimestamp() },
    unreadCount: { alice: 0, bob: increment(1) }, lastReadAt: { alice: serverTimestamp() },
    updatedAt: serverTimestamp(),
  }, { merge: true });
  batch.set(doc(alice, 'chats', chatId, 'messages', 'm1'), { ...message, createdAt: serverTimestamp() });
  await assertSucceeds(batch.commit());
  await assertSucceeds(getDoc(messageRef('bob')));
  await assertFails(getDoc(messageRef('charlie')));
  await assertFails(setDoc(doc(db('bob'), 'chats', chatId, 'messages', 'spoof'), message));
  await assertSucceeds(updateDoc(messageRef('bob'), { 'reactions.bob': '👍' }));
  await assertSucceeds(setDoc(messageRef('bob'), { reactions: { bob: '🔥' } }, { merge: true }));
  await assertSucceeds(setDoc(messageRef('bob'), { reactions: { bob: deleteField() } }, { merge: true }));
  await assertFails(updateDoc(messageRef('bob'), { 'reactions.alice': '🔥' }));
  await assertSucceeds(updateDoc(messageRef('bob'), { readBy: arrayUnion('bob') }));
  await assertFails(updateDoc(messageRef('bob'), { readBy: ['alice', 'bob', 'charlie'] }));
  await assertFails(updateDoc(messageRef('bob'), { deleted: true, content: '' }));
  await assertSucceeds(updateDoc(messageRef('alice'), { deleted: true, content: '' }));
});

test('recalling a message clears its metadata and its matching chat preview atomically', async () => {
  await env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(), 'chats', chatId), {
      ...chat, lastMessage: { messageId: 'm1', senderId: 'alice', type: 'TEXT', text: 'Hello' },
    });
    await setDoc(doc(ctx.firestore(), 'chats', chatId, 'messages', 'm1'), {
      ...message, caption: 'Private caption', fileMetaData: { latitude: 10 },
    });
  });
  await assertFails(updateDoc(messageRef('alice'), { deleted: true, content: '' }));
  const alice = db('alice');
  await assertSucceeds(runTransaction(alice, async (transaction) => {
    const currentChat = await transaction.get(doc(alice, 'chats', chatId));
    await transaction.get(doc(alice, 'chats', chatId, 'messages', 'm1'));
    transaction.update(doc(alice, 'chats', chatId, 'messages', 'm1'), {
      deleted: true, content: '', caption: deleteField(), fileMetaData: deleteField(),
    });
    if (currentChat.data().lastMessage.messageId === 'm1') {
      transaction.update(doc(alice, 'chats', chatId), {
        'lastMessage.text': '', 'lastMessage.type': 'DELETED',
      });
    }
  }));
  const saved = (await getDoc(messageRef('bob'))).data();
  if (saved.caption !== undefined || saved.fileMetaData !== undefined || saved.content !== '') {
    throw new Error('Recalled message still contains private data');
  }
  const savedChat = (await getDoc(chatRef('bob'))).data();
  if (savedChat.lastMessage.text !== '' || savedChat.lastMessage.type !== 'DELETED') {
    throw new Error('Recalled message still appears in chat preview');
  }
});

test('only the receiver can accept a friendship and outsiders cannot view it', async () => {
  await assertSucceeds(getDoc(doc(db('alice'), 'friendships', friendId)));
  await assertSucceeds(setDoc(doc(db('alice'), 'friendships', friendId), friend));
  await assertFails(getDoc(doc(db('charlie'), 'friendships', friendId)));
  await assertFails(updateDoc(doc(db('alice'), 'friendships', friendId), { status: 'ACCEPTED' }));
  await assertSucceeds(getDocs(query(collection(db('bob'), 'friendships'), where('receiverId', '==', 'bob'))));
  await assertSucceeds(getDocs(query(collection(db('alice'), 'friendships'),
    where('requesterId', '==', 'alice'), where('status', '==', 'PENDING'))));
  await assertSucceeds(updateDoc(doc(db('bob'), 'friendships', friendId), { status: 'ACCEPTED', updatedAt: new Date() }));
  await assertSucceeds(getDocs(query(collection(db('bob'), 'friendships'),
    where('receiverId', '==', 'bob'), where('status', '==', 'ACCEPTED'))));
  await assertFails(deleteDoc(doc(db('charlie'), 'friendships', friendId)));
  await assertSucceeds(deleteDoc(doc(db('alice'), 'friendships', friendId)));
});

test('avatar writes belong to the owner and require an image', async () => {
  const avatarPath = 'users/alice/avatar.jpg';
  const bytes = new Uint8Array([1, 2, 3]);
  await assertFails(uploadBytes(ref(bucket('bob'), avatarPath), bytes, { contentType: 'image/jpeg' }));
  await assertFails(uploadBytes(ref(bucket('alice'), avatarPath), bytes, { contentType: 'text/plain' }));
  await assertSucceeds(uploadBytes(ref(bucket('alice'), avatarPath), bytes, { contentType: 'image/jpeg' }));
  await assertSucceeds(getBytes(ref(bucket('bob'), avatarPath)));
  await assertSucceeds(uploadBytes(ref(bucket('alice'), avatarPath), bytes, { contentType: 'image/png' }));
  await assertFails(deleteObject(ref(bucket('alice'), avatarPath)));
});

test('storage objects are readable and creatable only by chat participants', async () => {
  await env.withSecurityRulesDisabled(async (ctx) => setDoc(doc(ctx.firestore(), 'chats', chatId), chat));
  const filePath = `chats/${chatId}/image/example.jpg`;
  const bytes = new Uint8Array([1, 2, 3]);
  await assertFails(uploadBytes(ref(bucket('charlie'), filePath), bytes, { contentType: 'image/jpeg' }));
  await assertSucceeds(uploadBytes(ref(bucket('alice'), filePath), bytes, { contentType: 'image/jpeg' }));
  await assertSucceeds(getBytes(ref(bucket('bob'), filePath)));
  await assertFails(getBytes(ref(bucket('charlie'), filePath)));
  await assertFails(uploadBytes(ref(bucket('bob'), filePath), bytes, { contentType: 'image/jpeg' }));
  await assertFails(deleteObject(ref(bucket('alice'), filePath)));
});

test('unauthenticated users cannot read profiles or create chats', async () => {
  const anon = env.unauthenticatedContext().firestore();
  await assertFails(getDoc(doc(anon, 'users', 'alice')));
  await assertFails(setDoc(doc(anon, 'chats', chatId), chat));
});
