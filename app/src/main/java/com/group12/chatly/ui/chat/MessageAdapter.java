package com.group12.chatly.ui.chat;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.res.ColorStateList;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import android.content.Context;
import android.text.TextUtils;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import androidx.core.content.res.ResourcesCompat;
import java.util.HashMap;
import java.util.Map;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.firebase.Timestamp;
import com.group12.chatly.R;
import com.group12.chatly.data.model.Message;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MessageAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int VIEW_TYPE_SENT = 1;
    private static final int VIEW_TYPE_RECEIVED = 2;
    private static final int VIEW_TYPE_TYPING = 3;
    private static final int VIEW_TYPE_DATE_HEADER = 4;
    private static final int VIEW_TYPE_SENT_IMAGE = 5;
    private static final int VIEW_TYPE_RECEIVED_IMAGE = 6;
    private static final int VIEW_TYPE_SENT_VIDEO = 7;
    private static final int VIEW_TYPE_RECEIVED_VIDEO = 8;
    private static final int VIEW_TYPE_SENT_VOICE = 9;
    private static final int VIEW_TYPE_RECEIVED_VOICE = 10;
    private static final int VIEW_TYPE_SENT_FILE = 11;
    private static final int VIEW_TYPE_RECEIVED_FILE = 12;
    private static final int VIEW_TYPE_SENT_LOCATION = 13;
    private static final int VIEW_TYPE_RECEIVED_LOCATION = 14;

    private final String currentUserId;
    private final List<DisplayItem> displayList = new ArrayList<>();
    private final SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm", Locale.getDefault());
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("EEE, dd/MM", Locale.getDefault());

    private long otherReadAtMillis = 0;
    private boolean showTyping = false;
    private String playingVoice;

    private final Map<String, CharSequence> translations = new HashMap<>();
    private RecyclerView recycler;

    @Override
    public void onAttachedToRecyclerView(@NonNull RecyclerView rv) {
        recycler = rv;
    }

    public boolean isTranslated(String messageId) {
        return translations.containsKey(messageId);
    }

    public void toggleTranslation(String messageId, String text, Context context) {
        if (translations.remove(messageId) != null) {
            refreshMessage(messageId);
            return;
        }
        Context app = context.getApplicationContext();
        translations.put(messageId, "Translating…");
        refreshMessage(messageId);
        MessageTranslator.translate(text, new MessageTranslator.Callback() {
            @Override
            public void onResult(String translated, String targetName) {
                if (!translations.containsKey(messageId)) return;
                android.text.SpannableString s =
                        new android.text.SpannableString(translated + "\nTranslated to " + targetName);
                int from = translated.length() + 1;
                s.setSpan(new android.text.style.RelativeSizeSpan(0.75f), from, s.length(), 0);
                s.setSpan(new android.text.style.ForegroundColorSpan(
                        ContextCompat.getColor(app, R.color.brand_primary)), from, s.length(), 0);
                translations.put(messageId, s);
                refreshMessage(messageId);
            }

            @Override
            public void onError(String message) {
                translations.remove(messageId);
                refreshMessage(messageId);
                android.widget.Toast.makeText(app, message, android.widget.Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void refreshMessage(String messageId) {
        for (int i = 0; i < displayList.size(); i++) {
            Message m = displayList.get(i).message;
            if (m != null && messageId.equals(m.getMessageId())) {
                notifyItemChanged(i);
                int pos = i;
                if (recycler != null && i == displayList.size() - 1) {
                    recycler.post(() -> recycler.smoothScrollToPosition(pos));
                }
                return;
            }
        }
    }

    private void bindTranslation(View item, Message msg) {
        TextView view = item.findViewById(R.id.tvTranslation);
        CharSequence s = msg.isDeleted() ? null : translations.get(msg.getMessageId());
        view.setVisibility(s == null ? View.GONE : View.VISIBLE);
        view.setText(s);
    }

    private boolean groupMode;
    private final Map<String, Member> members = new HashMap<>();

    private void bindQuote(View item, Message msg) {
        TextView quote = item.findViewById(R.id.tvReplyQuote);
        boolean show = !msg.isDeleted() && msg.getReplyTo() != null;
        quote.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show) quote.setText("↩ " + msg.getReplyTo());
    }

    public static class Member {
        public final String name, avatarUrl;
        public Member(String name, String avatarUrl) { this.name = name; this.avatarUrl = avatarUrl; }
    }

    public void setGroupMode(boolean groupMode) { this.groupMode = groupMode; }

    public void setMembers(Map<String, Member> map) {
        members.clear();
        members.putAll(map);
        notifyDataSetChanged();
    }

    static String initialsOf(String name) {
        if (name == null || name.trim().isEmpty()) return "?";
        String[] p = name.trim().split("\\s+");
        String first = p[0].substring(0, 1);
        String last = p.length > 1 ? p[p.length - 1].substring(0, 1) : "";
        return (first + last).toUpperCase(Locale.getDefault());
    }

    static void bindAvatar(TextView ini, ImageView img, Member m, String fallbackName) {
        String name = (m != null && m.name != null) ? m.name : fallbackName;
        ini.setText(initialsOf(name));
        boolean hasImg = m != null && !TextUtils.isEmpty(m.avatarUrl);
        img.setVisibility(hasImg ? View.VISIBLE : View.GONE);
        if (hasImg) Glide.with(img).load(m.avatarUrl).circleCrop().into(img);
    }

    public interface OnMessageClickListener {
        void onMessageLongClick(Message message);
    }

    public interface OnMediaClickListener {
        void onMediaClick(Message message);
    }

    private OnMessageClickListener listener;
    private OnMediaClickListener mediaClickListener;

    public MessageAdapter(String currentUserId) {
        this.currentUserId = currentUserId;
    }

    public void setOnMessageClickListener(OnMessageClickListener listener) {
        this.listener = listener;
    }

    public void setOnMediaClickListener(OnMediaClickListener mediaClickListener) {
        this.mediaClickListener = mediaClickListener;
    }

    public void setPlayingVoice(String source) {
        if (java.util.Objects.equals(playingVoice, source)) return;
        playingVoice = source;
        notifyDataSetChanged();
    }

    public void setMessages(List<Message> newMessages) {
        this.displayList.clear();
        if (newMessages != null && !newMessages.isEmpty()) {
            Calendar prevCal = null;

            for (Message msg : newMessages) {
                if (msg.getCreatedAt() != null) {
                    Date msgDate = msg.getCreatedAt().toDate();
                    Calendar msgCal = Calendar.getInstance();
                    msgCal.setTime(msgDate);

                    if (prevCal == null || !isSameDay(prevCal, msgCal)) {
                        String headerText = formatDateHeader(msgDate);
                        displayList.add(new DisplayItem(VIEW_TYPE_DATE_HEADER, null, headerText));
                        prevCal = msgCal;
                    }
                }

                // Tin hệ thống: dòng chữ giữa màn hình, dùng chung layout với header ngày
                if (Message.TYPE_SYSTEM.equals(msg.getType())) {
                    displayList.add(new DisplayItem(VIEW_TYPE_DATE_HEADER, null, msg.getContent()));
                    continue;
                }

                boolean isSent = msg.getSenderId() != null && msg.getSenderId().equals(currentUserId);
                String msgType = msg.getType() != null ? msg.getType() : Message.TYPE_TEXT;
                int type;
                if (msg.isDeleted()) {
                    type = isSent ? VIEW_TYPE_SENT : VIEW_TYPE_RECEIVED;
                } else if (Message.TYPE_IMAGE.equals(msgType)) {
                    type = isSent ? VIEW_TYPE_SENT_IMAGE : VIEW_TYPE_RECEIVED_IMAGE;
                } else if (Message.TYPE_VIDEO.equals(msgType)) {
                    type = isSent ? VIEW_TYPE_SENT_VIDEO : VIEW_TYPE_RECEIVED_VIDEO;
                } else if (Message.TYPE_VOICE.equals(msgType)) {
                    type = isSent ? VIEW_TYPE_SENT_VOICE : VIEW_TYPE_RECEIVED_VOICE;
                } else if (Message.TYPE_FILE.equals(msgType)) {
                    type = isSent ? VIEW_TYPE_SENT_FILE : VIEW_TYPE_RECEIVED_FILE;
                } else if (Message.TYPE_LOCATION.equals(msgType)) {
                    type = isSent ? VIEW_TYPE_SENT_LOCATION : VIEW_TYPE_RECEIVED_LOCATION;
                } else {
                    type = isSent ? VIEW_TYPE_SENT : VIEW_TYPE_RECEIVED;
                }
                displayList.add(new DisplayItem(type, msg, null));
            }
        }
        notifyDataSetChanged();
    }

    public void setOtherReadAtMillis(long millis) {
        if (this.otherReadAtMillis == millis) return;
        this.otherReadAtMillis = millis;
        notifyDataSetChanged();
    }

    public void setTyping(boolean typing) {
        if (this.showTyping == typing) return;
        this.showTyping = typing;
        if (typing) {
            notifyItemInserted(displayList.size());
        } else {
            notifyItemRemoved(displayList.size());
        }
    }

    @Override
    public int getItemViewType(int position) {
        if (position == displayList.size()) {
            return VIEW_TYPE_TYPING;
        }
        return displayList.get(position).type;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == VIEW_TYPE_DATE_HEADER) {
            return new DateHeaderViewHolder(inflater.inflate(R.layout.item_date_header, parent, false));
        } else if (viewType == VIEW_TYPE_SENT_IMAGE) {
            return new SentImageViewHolder(inflater.inflate(R.layout.item_message_sent_image, parent, false));
        } else if (viewType == VIEW_TYPE_RECEIVED_IMAGE) {
            return new ReceivedImageViewHolder(inflateReceived(inflater, R.layout.item_message_received_image, parent));
        } else if (viewType == VIEW_TYPE_SENT_VIDEO) {
            return new SentVideoViewHolder(inflater.inflate(R.layout.item_message_sent_video, parent, false));
        } else if (viewType == VIEW_TYPE_RECEIVED_VIDEO) {
            return new ReceivedVideoViewHolder(inflateReceived(inflater, R.layout.item_message_received_video, parent));
        } else if (viewType == VIEW_TYPE_SENT_VOICE) {
            return new SentVoiceViewHolder(inflater.inflate(R.layout.item_message_sent_voice, parent, false));
        } else if (viewType == VIEW_TYPE_RECEIVED_VOICE) {
            return new ReceivedVoiceViewHolder(inflateReceived(inflater, R.layout.item_message_received_voice, parent));
        } else if (viewType == VIEW_TYPE_SENT_FILE) {
            return new SentFileViewHolder(inflater.inflate(R.layout.item_message_sent_file, parent, false));
        } else if (viewType == VIEW_TYPE_RECEIVED_FILE) {
            return new ReceivedFileViewHolder(inflateReceived(inflater, R.layout.item_message_received_file, parent));
        } else if (viewType == VIEW_TYPE_SENT_LOCATION) {
            return new SentLocationViewHolder(inflater.inflate(R.layout.item_message_sent_location, parent, false));
        } else if (viewType == VIEW_TYPE_RECEIVED_LOCATION) {
            return new ReceivedLocationViewHolder(inflateReceived(inflater, R.layout.item_message_received_location, parent));
        } else if (viewType == VIEW_TYPE_SENT) {
            return new SentViewHolder(inflater.inflate(R.layout.item_message_sent, parent, false));
        } else if (viewType == VIEW_TYPE_TYPING) {
            return new TypingViewHolder(inflater.inflate(R.layout.item_typing_indicator, parent, false));
        } else {
            return new ReceivedViewHolder(inflateReceived(inflater, R.layout.item_message_received, parent));
        }
    }

    private View inflateReceived(LayoutInflater inf, int layout, ViewGroup parent) {
        View inner = inf.inflate(layout, parent, false);
        return groupMode ? wrapWithSender(parent.getContext(), inner) : inner;
    }

    /** [avatar 28dp] [tên người gửi / view tin nhắn gốc] — không đụng tới layout gốc. */
    private View wrapWithSender(Context c, View inner) {
        float d = c.getResources().getDisplayMetrics().density;
        int MATCH = ViewGroup.LayoutParams.MATCH_PARENT, WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutParams(new RecyclerView.LayoutParams(MATCH, WRAP));
        row.setPadding((int) (16 * d), 0, 0, 0);

        FrameLayout avatar = new FrameLayout(c);
        avatar.setId(R.id.group_sender_avatar);
        avatar.setBackgroundResource(R.drawable.bg_group_member_avatar);
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams((int) (28 * d), (int) (28 * d));
        ap.gravity = Gravity.BOTTOM;
        ap.bottomMargin = (int) (4 * d);
        row.addView(avatar, ap);

        TextView ini = new TextView(c);
        ini.setId(R.id.group_sender_initials);
        ini.setTextSize(10);
        ini.setTextColor(ContextCompat.getColor(c, R.color.brand_primary));
        ini.setTypeface(ResourcesCompat.getFont(c, R.font.nunito_extrabold));
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(WRAP, WRAP);
        ip.gravity = Gravity.CENTER;
        avatar.addView(ini, ip);

        ImageView img = new ImageView(c);
        img.setId(R.id.group_sender_image);
        img.setVisibility(View.GONE);
        avatar.addView(img, new FrameLayout.LayoutParams(MATCH, MATCH));

        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        row.addView(col, new LinearLayout.LayoutParams(0, WRAP, 1f));

        TextView name = new TextView(c);
        name.setId(R.id.group_sender_name);
        name.setTextSize(12);
        name.setTextColor(ContextCompat.getColor(c, R.color.brand_primary));
        name.setTypeface(ResourcesCompat.getFont(c, R.font.nunito_extrabold));
        name.setPadding((int) (8 * d), (int) (4 * d), 0, 0);
        col.addView(name, new LinearLayout.LayoutParams(WRAP, WRAP));

        inner.setPadding((int) (8 * d), inner.getPaddingTop(), inner.getPaddingRight(), inner.getPaddingBottom());
        col.addView(inner, new LinearLayout.LayoutParams(MATCH, WRAP));
        return row;
    }

    private boolean isReceivedType(int t) {
        return t == VIEW_TYPE_RECEIVED || t == VIEW_TYPE_RECEIVED_IMAGE || t == VIEW_TYPE_RECEIVED_VIDEO
                || t == VIEW_TYPE_RECEIVED_VOICE || t == VIEW_TYPE_RECEIVED_FILE || t == VIEW_TYPE_RECEIVED_LOCATION;
    }

    private boolean sameSenderAt(int pos, String uid) {
        if (pos < 0 || pos >= displayList.size()) return false;
        Message m = displayList.get(pos).message; // date header -> null
        return m != null && uid != null && uid.equals(m.getSenderId());
    }

    private void bindGroupSender(View row, int position) {
        Message msg = displayList.get(position).message;
        String uid = msg.getSenderId();
        Member m = members.get(uid);
        String fallback = msg.getSenderName() == null ? "?" : msg.getSenderName();

        TextView tvName = row.findViewById(R.id.group_sender_name);
        tvName.setText(m != null && m.name != null ? m.name : fallback);
        tvName.setVisibility(sameSenderAt(position - 1, uid) ? View.GONE : View.VISIBLE);   // chỉ tin đầu chuỗi

        View avatar = row.findViewById(R.id.group_sender_avatar);
        avatar.setVisibility(sameSenderAt(position + 1, uid) ? View.INVISIBLE : View.VISIBLE); // chỉ tin cuối chuỗi
        bindAvatar(row.findViewById(R.id.group_sender_initials),
                row.findViewById(R.id.group_sender_image), m, fallback);
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        if (holder instanceof TypingViewHolder) return;

        DisplayItem item = displayList.get(position);
        if (groupMode && isReceivedType(item.type)) bindGroupSender(holder.itemView, position);

        if (holder instanceof DateHeaderViewHolder) {
            ((DateHeaderViewHolder) holder).tvDateHeader.setText(item.dateText);
        } else if (holder instanceof SentImageViewHolder) {
            Message msg = item.message;
            SentImageViewHolder sent = (SentImageViewHolder) holder;
            bindMediaContent(sent.tvContent, msg);
            sent.tvTime.setText(formatTimestamp(msg.getCreatedAt()));
            bindStatus(sent.imgStatus, msg);
            bindReactions(sent.tvReaction, msg);
            loadMediaImage(sent.ivMessageImage, msg);
            setupLongClick(sent.llBubble, msg);
        } else if (holder instanceof ReceivedImageViewHolder) {
            Message msg = item.message;
            ReceivedImageViewHolder recv = (ReceivedImageViewHolder) holder;
            bindMediaContent(recv.tvContent, msg);
            recv.tvTime.setText(formatTimestamp(msg.getCreatedAt()));
            bindReactions(recv.tvReaction, msg);
            loadMediaImage(recv.ivMessageImage, msg);
            setupLongClick(recv.llBubble, msg);
        } else if (holder instanceof SentVideoViewHolder) {
            Message msg = item.message;
            SentVideoViewHolder sent = (SentVideoViewHolder) holder;
            bindMediaContent(sent.tvContent, msg);
            sent.tvTime.setText(formatTimestamp(msg.getCreatedAt()));
            bindStatus(sent.imgStatus, msg);
            bindReactions(sent.tvReaction, msg);
            loadMediaImage(sent.ivVideoThumbnail, msg);
            if (sent.ivPlayButton != null) {
                sent.ivPlayButton.setVisibility(msg.isDeleted() ? View.GONE : View.VISIBLE);
                setupMediaClick(sent.ivPlayButton, msg);
            }
            setupLongClick(sent.llBubble, msg);
        } else if (holder instanceof ReceivedVideoViewHolder) {
            Message msg = item.message;
            ReceivedVideoViewHolder recv = (ReceivedVideoViewHolder) holder;
            bindMediaContent(recv.tvContent, msg);
            recv.tvTime.setText(formatTimestamp(msg.getCreatedAt()));
            bindReactions(recv.tvReaction, msg);
            loadMediaImage(recv.ivVideoThumbnail, msg);
            if (recv.ivPlayButton != null) {
                recv.ivPlayButton.setVisibility(msg.isDeleted() ? View.GONE : View.VISIBLE);
                setupMediaClick(recv.ivPlayButton, msg);
            }
            setupLongClick(recv.llBubble, msg);
        } else if (holder instanceof SentVoiceViewHolder) {
            Message msg = item.message;
            SentVoiceViewHolder sent = (SentVoiceViewHolder) holder;
            bindVoiceInfo(sent.tvDuration, msg);
            sent.tvTime.setText(formatTimestamp(msg.getCreatedAt()));
            bindStatus(sent.imgStatus, msg);
            bindReactions(sent.tvReaction, msg);
            bindVoiceButton(sent.ivPlayButton, msg, true);
            setupMediaClick(sent.llBubble, msg);
            setupLongClick(sent.llBubble, msg);
        } else if (holder instanceof ReceivedVoiceViewHolder) {
            Message msg = item.message;
            ReceivedVoiceViewHolder recv = (ReceivedVoiceViewHolder) holder;
            bindVoiceInfo(recv.tvDuration, msg);
            recv.tvTime.setText(formatTimestamp(msg.getCreatedAt()));
            bindReactions(recv.tvReaction, msg);
            bindVoiceButton(recv.ivPlayButton, msg, false);
            setupMediaClick(recv.llBubble, msg);
            setupLongClick(recv.llBubble, msg);
        } else if (holder instanceof SentFileViewHolder) {
            Message msg = item.message;
            SentFileViewHolder sent = (SentFileViewHolder) holder;
            bindFileInfo(sent.tvFileName, sent.tvSubDetails, msg);
            sent.tvTime.setText(formatTimestamp(msg.getCreatedAt()));
            bindStatus(sent.imgStatus, msg);
            bindReactions(sent.tvReaction, msg);
            setupMediaClick(sent.llBubble, msg);
            setupMediaClick(sent.ivDownloadButton, msg);
            setupLongClick(sent.llBubble, msg);
        } else if (holder instanceof ReceivedFileViewHolder) {
            Message msg = item.message;
            ReceivedFileViewHolder recv = (ReceivedFileViewHolder) holder;
            bindFileInfo(recv.tvFileName, recv.tvSubDetails, msg);
            recv.tvTime.setText(formatTimestamp(msg.getCreatedAt()));
            bindReactions(recv.tvReaction, msg);
            setupMediaClick(recv.llBubble, msg);
            setupMediaClick(recv.ivDownloadButton, msg);
            setupLongClick(recv.llBubble, msg);
        } else if (holder instanceof SentLocationViewHolder) {
            Message msg = item.message;
            SentLocationViewHolder sent = (SentLocationViewHolder) holder;
            bindLocationInfo(sent.tvLocationTitle, sent.tvLocationAddress, msg);
            sent.tvTime.setText(formatTimestamp(msg.getCreatedAt()));
            bindStatus(sent.imgStatus, msg);
            bindReactions(sent.tvReaction, msg);
            loadLocationPreview(sent.ivMapThumbnail, msg);
            setupLongClick(sent.llBubble, msg);
            if (sent.llBubble != null) {
                sent.llBubble.setOnClickListener(v -> {
                    if (mediaClickListener != null && !msg.isDeleted()) {
                        mediaClickListener.onMediaClick(msg);
                    }
                });
            }
        } else if (holder instanceof ReceivedLocationViewHolder) {
            Message msg = item.message;
            ReceivedLocationViewHolder recv = (ReceivedLocationViewHolder) holder;
            bindLocationInfo(recv.tvLocationTitle, recv.tvLocationAddress, msg);
            recv.tvTime.setText(formatTimestamp(msg.getCreatedAt()));
            bindReactions(recv.tvReaction, msg);
            loadLocationPreview(recv.ivMapThumbnail, msg);
            setupLongClick(recv.llBubble, msg);
            if (recv.llBubble != null) {
                recv.llBubble.setOnClickListener(v -> {
                    if (mediaClickListener != null && !msg.isDeleted()) {
                        mediaClickListener.onMediaClick(msg);
                    }
                });
            }
        } else if (holder instanceof SentViewHolder) {
            Message msg = item.message;
            SentViewHolder sent = (SentViewHolder) holder;
            bindQuote(sent.itemView, msg);
            bindTranslation(sent.itemView, msg);
            if (msg.isDeleted()) {
                sent.tvContent.setText(R.string.chat_message_deleted);
                sent.tvContent.setAlpha(0.6f);
            } else {
                sent.tvContent.setText(msg.getContent());
                sent.tvContent.setAlpha(1.0f);
            }
            sent.tvTime.setText(formatTimestamp(msg.getCreatedAt()));
            bindStatus(sent.imgStatus, msg);
            bindReactions(sent.tvReaction, msg);
            setupLongClick(sent.llBubble != null ? sent.llBubble : sent.itemView, msg);
        } else if (holder instanceof ReceivedViewHolder) {
            Message msg = item.message;
            ReceivedViewHolder recv = (ReceivedViewHolder) holder;
            bindQuote(recv.itemView, msg);
            bindTranslation(recv.itemView, msg);
            if (msg.isDeleted()) {
                recv.tvContent.setText(R.string.chat_message_deleted);
                recv.tvContent.setAlpha(0.6f);
            } else {
                recv.tvContent.setText(msg.getContent());
                recv.tvContent.setAlpha(1.0f);
            }
            recv.tvTime.setText(formatTimestamp(msg.getCreatedAt()));
            bindReactions(recv.tvReaction, msg);
            setupLongClick(recv.llBubble != null ? recv.llBubble : recv.itemView, msg);
        }
    }

    private static String formatDuration(Object seconds) {
        if (!(seconds instanceof Number)) return "0:00";
        long total = ((Number) seconds).longValue();
        return String.format(Locale.getDefault(), "%d:%02d", total / 60, total % 60);
    }

    private static String formatFileSize(Object bytes) {
        if (!(bytes instanceof Number)) return "";
        double b = ((Number) bytes).doubleValue();
        if (b < 1024) return ((long) b) + " B";
        if (b < 1024 * 1024) return String.format(Locale.getDefault(), "%.0f KB", b / 1024);
        return String.format(Locale.getDefault(), "%.1f MB", b / (1024 * 1024));
    }

    private void bindVoiceInfo(TextView tvDuration, Message msg) {
        java.util.Map<String, Object> meta = msg.getFileMetaData();
        tvDuration.setText(formatDuration(meta != null ? meta.get("duration") : null));
    }

    private void bindVoiceButton(ImageView button, Message msg, boolean sent) {
        if (button == null) return;
        boolean playing = playingVoice != null && playingVoice.equals(msg.getContent());
        button.setImageResource(playing ? R.drawable.ic_voice_pause
                : sent ? R.drawable.ic_play_sent : R.drawable.ic_play_received);
        setupMediaClick(button, msg);
    }

    private void setupMediaClick(View view, Message msg) {
        if (view == null) return;
        view.setOnClickListener(v -> {
            if (mediaClickListener != null && !msg.isDeleted()) mediaClickListener.onMediaClick(msg);
        });
    }

    private void loadLocationPreview(ImageView imageView, Message msg) {
        if (imageView == null) return;
        Glide.with(imageView.getContext()).clear(imageView);
        imageView.setImageResource(R.drawable.bg_map_placeholder);
        setupMediaClick(imageView, msg);
        setupLongClick(imageView, msg);
    }

    private void bindFileInfo(TextView tvFileName, TextView tvSubDetails, Message msg) {
        java.util.Map<String, Object> meta = msg.getFileMetaData();
        String name = (meta != null && meta.get("fileName") != null)
                ? String.valueOf(meta.get("fileName"))
                : tvFileName.getContext().getString(R.string.chat_file_default_name);
        tvFileName.setText(name);

        int dot = name.lastIndexOf('.');
        String ext = (dot >= 0 && dot < name.length() - 1)
                ? name.substring(dot + 1).toUpperCase(Locale.ROOT) : "";
        String size = formatFileSize(meta != null ? meta.get("fileSize") : null);

        String sub;
        if (ext.isEmpty()) sub = size;
        else if (size.isEmpty()) sub = ext;
        else sub = ext + " · " + size;
        tvSubDetails.setText(sub);
    }

    private void bindLocationInfo(TextView tvTitle, TextView tvAddress, Message msg) {
        if (tvTitle == null || tvAddress == null) return;

        String caption = msg.getCaption();
        if (caption != null && !caption.trim().isEmpty()) {
            tvTitle.setText(caption);
        } else {
            tvTitle.setText(tvTitle.getContext().getString(R.string.chat_location_default_title));
        }

        java.util.Map<String, Object> meta = msg.getFileMetaData();
        Object address = meta != null ? meta.get("address") : null;
        String addressText = address != null ? String.valueOf(address) : "";

        tvAddress.setText(addressText);
        tvAddress.setVisibility(addressText.trim().isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void bindMediaContent(TextView tvContent, Message msg) {
        if (tvContent == null || msg == null) return;
        if (msg.isDeleted()) {
            tvContent.setText(R.string.chat_message_deleted);
            tvContent.setAlpha(0.6f);
            tvContent.setVisibility(View.VISIBLE);
            return;
        }

        tvContent.setAlpha(1.0f);
        String captionText = msg.getCaption();
        if (captionText != null && !captionText.trim().isEmpty()) {
            tvContent.setText(captionText);
            tvContent.setVisibility(View.VISIBLE);
        } else {
            tvContent.setVisibility(View.GONE);
        }
    }

    private void loadMediaImage(ImageView imageView, Message msg) {
        if (imageView == null || msg == null) return;
        if (msg.isDeleted()) {
            imageView.setVisibility(View.GONE);
            return;
        }

        imageView.setVisibility(View.VISIBLE);
        String mediaUrl = msg.getContent();

        if (mediaUrl != null && !mediaUrl.trim().isEmpty()) {
            Glide.with(imageView.getContext())
                    .load(mediaUrl)
                    .placeholder(R.drawable.bg_media_placeholder)
                    .error(R.drawable.bg_media_placeholder)
                    .into(imageView);
        } else {
            Glide.with(imageView.getContext()).clear(imageView);
            imageView.setImageResource(R.drawable.bg_media_placeholder);
        }

        imageView.setOnClickListener(v -> {
            if (mediaClickListener != null && !msg.isDeleted()) {
                mediaClickListener.onMediaClick(msg);
            }
        });
        setupLongClick(imageView, msg);
    }

    private void setupLongClick(View targetView, Message msg) {
        if (targetView == null) return;
        targetView.setOnLongClickListener(v -> {
            if (listener != null && !msg.isDeleted()) {
                listener.onMessageLongClick(msg);
                return true;
            }
            return false;
        });
    }

    @Override
    public void onViewAttachedToWindow(@NonNull RecyclerView.ViewHolder holder) {
        super.onViewAttachedToWindow(holder);
        if (holder instanceof TypingViewHolder) {
            ((TypingViewHolder) holder).startAnimation();
        }
    }

    @Override
    public void onViewDetachedFromWindow(@NonNull RecyclerView.ViewHolder holder) {
        super.onViewDetachedFromWindow(holder);
        if (holder instanceof TypingViewHolder) {
            ((TypingViewHolder) holder).stopAnimation();
        }
    }

    private void bindStatus(ImageView imgStatus, Message msg) {
        long createdMillis = msg.getCreatedAt() == null ? 0 : msg.getCreatedAt().toDate().getTime();
        boolean seen = createdMillis > 0 && createdMillis <= otherReadAtMillis;

        imgStatus.setImageResource(seen ? R.drawable.ic_double_check : R.drawable.ic_single_check);
        int colorRes = seen ? R.color.accent : R.color.msg_tick_sent;
        ImageViewCompat.setImageTintList(imgStatus,
                ColorStateList.valueOf(ContextCompat.getColor(imgStatus.getContext(), colorRes)));
    }

    private void bindReactions(TextView tvReaction, Message msg) {
        if (tvReaction == null) return;
        if (msg == null || msg.isDeleted()) {
            tvReaction.setVisibility(View.GONE);
            return;
        }
        java.util.Map<String, String> reactions = msg.getReactions();
        if (reactions != null && !reactions.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            java.util.Set<String> unique = new java.util.LinkedHashSet<>(reactions.values());
            for (String emoji : unique) {
                if (emoji != null) sb.append(emoji);
            }
            if (sb.length() > 0) {
                tvReaction.setText(sb.toString());
                tvReaction.setVisibility(View.VISIBLE);
                return;
            }
        }
        tvReaction.setVisibility(View.GONE);
    }

    @Override
    public int getItemCount() {
        return displayList.size() + (showTyping ? 1 : 0);
    }

    private String formatTimestamp(Timestamp timestamp) {
        if (timestamp == null) return "";
        return timeFormat.format(timestamp.toDate());
    }

    private String formatDateHeader(Date date) {
        if (DateUtils.isToday(date.getTime())) {
            return "TODAY - " + timeFormat.format(date);
        } else if (isYesterday(date)) {
            return "YESTERDAY";
        } else {
            return dateFormat.format(date).toUpperCase(Locale.getDefault());
        }
    }

    private boolean isSameDay(Calendar cal1, Calendar cal2) {
        return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) &&
                cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR);
    }

    private boolean isYesterday(Date date) {
        Calendar yesterday = Calendar.getInstance();
        yesterday.add(Calendar.DAY_OF_YEAR, -1);

        Calendar msgCal = Calendar.getInstance();
        msgCal.setTime(date);

        return isSameDay(yesterday, msgCal);
    }

    public static class DisplayItem {
        public final int type;
        public final Message message;
        public final String dateText;

        public DisplayItem(int type, Message message, String dateText) {
            this.type = type;
            this.message = message;
            this.dateText = dateText;
        }
    }

    static class DateHeaderViewHolder extends RecyclerView.ViewHolder {
        TextView tvDateHeader;

        DateHeaderViewHolder(@NonNull View itemView) {
            super(itemView);
            tvDateHeader = itemView.findViewById(R.id.tvDateHeader);
        }
    }

    static class SentViewHolder extends RecyclerView.ViewHolder {
        View llBubble;
        TextView tvContent, tvTime, tvReaction;
        ImageView imgStatus;

        SentViewHolder(@NonNull View itemView) {
            super(itemView);
            llBubble = itemView.findViewById(R.id.ll_bubble);
            tvContent = itemView.findViewById(R.id.tvMessageContent);
            tvTime = itemView.findViewById(R.id.tvMessageTime);
            tvReaction = itemView.findViewById(R.id.tvReaction);
            imgStatus = itemView.findViewById(R.id.imgStatus);
        }
    }

    static class ReceivedViewHolder extends RecyclerView.ViewHolder {
        View llBubble;
        TextView tvContent, tvTime, tvReaction;

        ReceivedViewHolder(@NonNull View itemView) {
            super(itemView);
            llBubble = itemView.findViewById(R.id.ll_bubble);
            tvContent = itemView.findViewById(R.id.tvMessageContent);
            tvTime = itemView.findViewById(R.id.tvMessageTime);
            tvReaction = itemView.findViewById(R.id.tvReaction);
        }
    }

    static class SentImageViewHolder extends RecyclerView.ViewHolder {
        View llBubble;
        ImageView ivMessageImage, imgStatus;
        TextView tvContent, tvTime, tvReaction;

        SentImageViewHolder(@NonNull View itemView) {
            super(itemView);
            llBubble = itemView.findViewById(R.id.ll_bubble);
            ivMessageImage = itemView.findViewById(R.id.ivMessageImage);
            tvContent = itemView.findViewById(R.id.tvMessageContent);
            tvTime = itemView.findViewById(R.id.tvMessageTime);
            tvReaction = itemView.findViewById(R.id.tvReaction);
            imgStatus = itemView.findViewById(R.id.imgStatus);
        }
    }

    static class ReceivedImageViewHolder extends RecyclerView.ViewHolder {
        View llBubble;
        ImageView ivMessageImage;
        TextView tvContent, tvTime, tvReaction;

        ReceivedImageViewHolder(@NonNull View itemView) {
            super(itemView);
            llBubble = itemView.findViewById(R.id.ll_bubble);
            ivMessageImage = itemView.findViewById(R.id.ivMessageImage);
            tvContent = itemView.findViewById(R.id.tvMessageContent);
            tvTime = itemView.findViewById(R.id.tvMessageTime);
            tvReaction = itemView.findViewById(R.id.tvReaction);
        }
    }

    static class SentVideoViewHolder extends RecyclerView.ViewHolder {
        View llBubble;
        ImageView ivVideoThumbnail, ivPlayButton, imgStatus;
        TextView tvContent, tvTime, tvReaction;

        SentVideoViewHolder(@NonNull View itemView) {
            super(itemView);
            llBubble = itemView.findViewById(R.id.ll_bubble);
            ivVideoThumbnail = itemView.findViewById(R.id.ivVideoThumbnail);
            ivPlayButton = itemView.findViewById(R.id.ivPlayButton);
            tvContent = itemView.findViewById(R.id.tvMessageContent);
            tvTime = itemView.findViewById(R.id.tvMessageTime);
            tvReaction = itemView.findViewById(R.id.tvReaction);
            imgStatus = itemView.findViewById(R.id.imgStatus);
        }
    }

    static class ReceivedVideoViewHolder extends RecyclerView.ViewHolder {
        View llBubble;
        ImageView ivVideoThumbnail, ivPlayButton;
        TextView tvContent, tvTime, tvReaction;

        ReceivedVideoViewHolder(@NonNull View itemView) {
            super(itemView);
            llBubble = itemView.findViewById(R.id.ll_bubble);
            ivVideoThumbnail = itemView.findViewById(R.id.ivVideoThumbnail);
            ivPlayButton = itemView.findViewById(R.id.ivPlayButton);
            tvContent = itemView.findViewById(R.id.tvMessageContent);
            tvTime = itemView.findViewById(R.id.tvMessageTime);
            tvReaction = itemView.findViewById(R.id.tvReaction);
        }
    }

    static class SentVoiceViewHolder extends RecyclerView.ViewHolder {
        View llBubble;
        ImageView ivPlayButton, ivWaveform, imgStatus;
        TextView tvDuration, tvTime, tvReaction;

        SentVoiceViewHolder(@NonNull View itemView) {
            super(itemView);
            llBubble = itemView.findViewById(R.id.ll_bubble);
            ivPlayButton = itemView.findViewById(R.id.ivPlayButton);
            ivWaveform = itemView.findViewById(R.id.ivWaveform);
            tvDuration = itemView.findViewById(R.id.tvDuration);
            tvTime = itemView.findViewById(R.id.tvMessageTime);
            tvReaction = itemView.findViewById(R.id.tvReaction);
            imgStatus = itemView.findViewById(R.id.imgStatus);
        }
    }

    static class ReceivedVoiceViewHolder extends RecyclerView.ViewHolder {
        View llBubble;
        ImageView ivPlayButton, ivWaveform;
        TextView tvDuration, tvTime, tvReaction;

        ReceivedVoiceViewHolder(@NonNull View itemView) {
            super(itemView);
            llBubble = itemView.findViewById(R.id.ll_bubble);
            ivPlayButton = itemView.findViewById(R.id.ivPlayButton);
            ivWaveform = itemView.findViewById(R.id.ivWaveform);
            tvDuration = itemView.findViewById(R.id.tvDuration);
            tvTime = itemView.findViewById(R.id.tvMessageTime);
            tvReaction = itemView.findViewById(R.id.tvReaction);
        }
    }

    static class SentFileViewHolder extends RecyclerView.ViewHolder {
        View llBubble;
        ImageView ivFileIcon, ivDownloadButton, imgStatus;
        TextView tvFileName, tvSubDetails, tvTime, tvReaction;

        SentFileViewHolder(@NonNull View itemView) {
            super(itemView);
            llBubble = itemView.findViewById(R.id.ll_bubble);
            ivFileIcon = itemView.findViewById(R.id.ivFileIcon);
            ivDownloadButton = itemView.findViewById(R.id.ivDownloadButton);
            tvFileName = itemView.findViewById(R.id.tvFileName);
            tvSubDetails = itemView.findViewById(R.id.tvSubDetails);
            tvTime = itemView.findViewById(R.id.tvMessageTime);
            tvReaction = itemView.findViewById(R.id.tvReaction);
            imgStatus = itemView.findViewById(R.id.imgStatus);
        }
    }

    static class ReceivedFileViewHolder extends RecyclerView.ViewHolder {
        View llBubble;
        ImageView ivFileIcon, ivDownloadButton;
        TextView tvFileName, tvSubDetails, tvTime, tvReaction;

        ReceivedFileViewHolder(@NonNull View itemView) {
            super(itemView);
            llBubble = itemView.findViewById(R.id.ll_bubble);
            ivFileIcon = itemView.findViewById(R.id.ivFileIcon);
            ivDownloadButton = itemView.findViewById(R.id.ivDownloadButton);
            tvFileName = itemView.findViewById(R.id.tvFileName);
            tvSubDetails = itemView.findViewById(R.id.tvSubDetails);
            tvTime = itemView.findViewById(R.id.tvMessageTime);
            tvReaction = itemView.findViewById(R.id.tvReaction);
        }
    }

    static class SentLocationViewHolder extends RecyclerView.ViewHolder {
        View llBubble;
        ImageView ivMapThumbnail, imgStatus;
        TextView tvLocationTitle, tvLocationAddress, tvTime, tvReaction;

        SentLocationViewHolder(@NonNull View itemView) {
            super(itemView);
            llBubble = itemView.findViewById(R.id.ll_bubble);
            ivMapThumbnail = itemView.findViewById(R.id.ivMapThumbnail);
            tvLocationTitle = itemView.findViewById(R.id.tvLocationTitle);
            tvLocationAddress = itemView.findViewById(R.id.tvLocationAddress);
            tvTime = itemView.findViewById(R.id.tvMessageTime);
            tvReaction = itemView.findViewById(R.id.tvReaction);
            imgStatus = itemView.findViewById(R.id.imgStatus);
        }
    }

    static class ReceivedLocationViewHolder extends RecyclerView.ViewHolder {
        View llBubble;
        ImageView ivMapThumbnail;
        TextView tvLocationTitle, tvLocationAddress, tvTime, tvReaction;

        ReceivedLocationViewHolder(@NonNull View itemView) {
            super(itemView);
            llBubble = itemView.findViewById(R.id.ll_bubble);
            ivMapThumbnail = itemView.findViewById(R.id.ivMapThumbnail);
            tvLocationTitle = itemView.findViewById(R.id.tvLocationTitle);
            tvLocationAddress = itemView.findViewById(R.id.tvLocationAddress);
            tvTime = itemView.findViewById(R.id.tvMessageTime);
            tvReaction = itemView.findViewById(R.id.tvReaction);
        }
    }

    static class TypingViewHolder extends RecyclerView.ViewHolder {
        private final View[] dots;
        private final List<ObjectAnimator> animators = new ArrayList<>();

        TypingViewHolder(@NonNull View itemView) {
            super(itemView);
            dots = new View[]{
                    itemView.findViewById(R.id.dot1),
                    itemView.findViewById(R.id.dot2),
                    itemView.findViewById(R.id.dot3)
            };
        }

        void startAnimation() {
            stopAnimation();
            float lift = -4 * itemView.getResources().getDisplayMetrics().density;
            for (int i = 0; i < dots.length; i++) {
                ObjectAnimator animator = ObjectAnimator.ofFloat(dots[i], View.TRANSLATION_Y, 0f, lift, 0f);
                animator.setDuration(600);
                animator.setRepeatCount(ValueAnimator.INFINITE);
                animator.setStartDelay(i * 150L);
                animator.start();
                animators.add(animator);
            }
        }

        void stopAnimation() {
            for (ObjectAnimator animator : animators) {
                animator.cancel();
            }
            animators.clear();
            for (View dot : dots) {
                dot.setTranslationY(0f);
            }
        }
    }
}
