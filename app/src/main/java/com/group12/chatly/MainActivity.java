package com.group12.chatly;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.firestore.ListenerRegistration;
import com.group12.chatly.data.repository.AuthCallback;
import com.group12.chatly.data.repository.AuthRepository;
import com.group12.chatly.data.repository.CallRepository;
import com.group12.chatly.ui.call.IncomingCallActivity;
import com.group12.chatly.ui.call.IncomingVideoCallActivity;
import com.group12.chatly.ui.chats.ChatsFragment;
import com.group12.chatly.ui.contacts.ContactsFragment;
import com.group12.chatly.ui.profile.ProfileFragment;

public class MainActivity extends AppCompatActivity {

    private static final String TAG_CHATS = "tab_chats";
    private static final String TAG_CONTACTS = "tab_contacts";
    private static final String TAG_PROFILE = "tab_profile";

    private Fragment chats, contacts, profile, active;
    private ListenerRegistration incomingCallListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Thanh trạng thái: icon trắng (header xanh). Thanh điều hướng: icon tối (nền trắng).
        EdgeToEdge.enable(this,
                SystemBarStyle.dark(Color.TRANSPARENT),
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT));
        setContentView(R.layout.activity_main);

        View rootMain = findViewById(R.id.main);
        if (rootMain != null) {
            ViewCompat.setOnApplyWindowInsetsListener(rootMain, (v, insets) -> {
                Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                v.setPadding(0, bars.top, 0, 0);
                return insets;
            });
        }

        BottomNavigationView bottomNav = findViewById(R.id.bottom_nav);
        final int basePaddingBottom = bottomNav.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(bottomNav, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(v.getPaddingLeft(), v.getPaddingTop(),
                    v.getPaddingRight(), basePaddingBottom + bars.bottom);
            return insets;
        });

        FragmentManager fm = getSupportFragmentManager();
        if (savedInstanceState == null) {
            chats = new ChatsFragment();
            contacts = new ContactsFragment();
            profile = new ProfileFragment();
            fm.beginTransaction()
                    .add(R.id.fragment_container, profile, TAG_PROFILE).hide(profile)
                    .add(R.id.fragment_container, contacts, TAG_CONTACTS).hide(contacts)
                    .add(R.id.fragment_container, chats, TAG_CHATS)
                    .commit();
            active = chats;
        } else {
            chats = fm.findFragmentByTag(TAG_CHATS);
            contacts = fm.findFragmentByTag(TAG_CONTACTS);
            profile = fm.findFragmentByTag(TAG_PROFILE);
            active = !chats.isHidden() ? chats : !contacts.isHidden() ? contacts : profile;
        }

        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_chats) show(chats);
            else if (id == R.id.nav_contacts) show(contacts);
            else if (id == R.id.nav_profile) show(profile);
            else return false;
            return true;
        });

        AuthRepository.getInstance().syncCurrentFcmToken();
        AuthRepository.getInstance().updateOnlineStatus(true);
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1001);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        String uid = AuthRepository.getInstance().getCurrentUserId();
        if (uid != null && incomingCallListener == null) {
            incomingCallListener = CallRepository.getInstance().listenIncomingCalls(uid,
                    new AuthCallback<CallRepository.IncomingCallInvitation>() {
                        @Override
                        public void onSuccess(CallRepository.IncomingCallInvitation invite) {
                            if (isFinishing() || isDestroyed()) return;
                            boolean isVideo = CallRepository.CALL_TYPE_VIDEO.equals(invite.callType);
                            Intent callIntent = new Intent(MainActivity.this,
                                    isVideo ? IncomingVideoCallActivity.class : IncomingCallActivity.class);
                            callIntent.putExtra("call_room_id", invite.callRoomId);
                            callIntent.putExtra("caller_id", invite.callerId);
                            callIntent.putExtra("caller_name", invite.callerName);
                            startActivity(callIntent);
                        }

                        @Override
                        public void onFailure(String errorMessage) {
                        }
                    });
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (incomingCallListener != null) {
            incomingCallListener.remove();
            incomingCallListener = null;
        }
    }

    private void show(Fragment target) {
        if (target == active) return;
        getSupportFragmentManager().beginTransaction()
                .hide(active).show(target).commit();
        active = target;
    }
}