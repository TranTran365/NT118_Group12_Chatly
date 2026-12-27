package com.group12.chatly.ui.chat;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.group12.chatly.data.model.Message;
import com.group12.chatly.ui.media.MediaViewerActivity;

import java.util.ArrayList;
import java.util.List;

public class ChatMediaGalleryActivity extends AppCompatActivity {
    public static final String EXTRA_CHAT_ID = "extra_chat_id";
    private final List<Message> items = new ArrayList<>();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        String chatId = getIntent().getStringExtra(EXTRA_CHAT_ID);
        if (chatId == null) { finish(); return; }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);
        TextView title = new TextView(this);
        title.setText("←  Media & files");
        title.setTextSize(18);
        title.setPadding(dp(16), dp(16), dp(16), dp(16));
        title.setOnClickListener(v -> finish());
        RecyclerView rv = new RecyclerView(this);
        root.addView(title);
        root.addView(rv);
        setContentView(root);

        GridLayoutManager grid = new GridLayoutManager(this, 3);
        grid.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            @Override public int getSpanSize(int p) { return isFile(items.get(p)) ? 3 : 1; }
        });
        rv.setLayoutManager(grid);
        Adapter adapter = new Adapter();
        rv.setAdapter(adapter);

        FirebaseFirestore.getInstance().collection("chats").document(chatId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.DESCENDING).limit(300).get()
                .addOnSuccessListener(q -> {
                    for (DocumentSnapshot d : q.getDocuments()) {
                        Message m = d.toObject(Message.class);
                        if (m == null || m.isDeleted()) continue;
                        if (Message.TYPE_IMAGE.equals(m.getType())
                                || Message.TYPE_VIDEO.equals(m.getType()) || isFile(m)) items.add(m);
                    }
                    adapter.notifyDataSetChanged();
                    if (items.isEmpty()) title.setText("←  No media yet");
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    private static boolean isFile(Message m) { return Message.TYPE_FILE.equals(m.getType()); }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private void open(Message m) {
        if (isFile(m)) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(m.getContent())));
            } catch (android.content.ActivityNotFoundException e) {
                Toast.makeText(this, "No app can open this file", Toast.LENGTH_SHORT).show();
            }
            return;
        }
        Intent i = new Intent(this, MediaViewerActivity.class);
        i.putExtra(MediaViewerActivity.EXTRA_MEDIA_URL, m.getContent());
        i.putExtra(MediaViewerActivity.EXTRA_MEDIA_TYPE, m.getType());
        i.putExtra(MediaViewerActivity.EXTRA_MEDIA_TITLE,
                m.getCaption() != null ? m.getCaption() : "Media");
        startActivity(i);
    }

    private class Adapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        @Override public int getItemCount() { return items.size(); }
        @Override public int getItemViewType(int p) { return isFile(items.get(p)) ? 1 : 0; }

        @NonNull @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            android.view.View v;
            if (type == 1) {
                TextView t = new TextView(parent.getContext());
                t.setPadding(dp(16), dp(14), dp(16), dp(14));
                v = t;
            } else {
                ImageView img = new ImageView(parent.getContext());
                img.setScaleType(ImageView.ScaleType.CENTER_CROP);
                img.setPadding(dp(1), dp(1), dp(1), dp(1));
                v = img;
            }
            v.setLayoutParams(new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    type == 1 ? ViewGroup.LayoutParams.WRAP_CONTENT : parent.getWidth() / 3));
            return new RecyclerView.ViewHolder(v) { };
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder h, int p) {
            Message m = items.get(p);
            h.itemView.setOnClickListener(v -> open(m));
            if (isFile(m)) {
                ((TextView) h.itemView).setText("📎  " + (m.getCaption() != null ? m.getCaption() : "File"));
            } else {
                Glide.with(ChatMediaGalleryActivity.this).load(m.getContent())
                        .into((ImageView) h.itemView);
            }
        }
    }
}