package com.group12.chatly.ui.contacts;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;

import com.group12.chatly.R;

public class UnblockFriendDialogFragment extends DialogFragment {

    public static final String TAG = "UnblockFriendDialog";
    private static final String ARG_NAME = "arg_name";

    /** Host (Activity) implement để nhận kết quả. */
    public interface Listener {
        void onUnblockConfirmed();
    }

    public static UnblockFriendDialogFragment newInstance(String friendName) {
        UnblockFriendDialogFragment f = new UnblockFriendDialogFragment();
        Bundle args = new Bundle();
        args.putString(ARG_NAME, friendName);
        f.setArguments(args);
        return f;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setStyle(DialogFragment.STYLE_NO_TITLE, android.R.style.Theme_Translucent_NoTitleBar);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        // Dùng lại layout của dialog block, chỉ đổi icon + chữ
        View view = inflater.inflate(R.layout.dialog_block_friend, container, false);

        String fullName = getArguments() != null ? getArguments().getString(ARG_NAME, "") : "";
        String name = firstName(fullName);

        ((ImageView) view.findViewById(R.id.ivBlockIcon)).setImageResource(R.drawable.ic_priv_shield_check);
        ((TextView) view.findViewById(R.id.tvBlockTitle))
                .setText(getString(R.string.unblock_dialog_title, name));
        ((TextView) view.findViewById(R.id.tvBlockMessage))
                .setText(getString(R.string.unblock_dialog_message, name));
        ((TextView) view.findViewById(R.id.btnBlockConfirm)).setText(R.string.blocked_people_unblock);

        view.findViewById(R.id.rootBlockDialog).setOnClickListener(v -> dismiss());
        view.findViewById(R.id.btnBlockCancel).setOnClickListener(v -> dismiss());
        view.findViewById(R.id.btnBlockConfirm).setOnClickListener(v -> {
            Object host = getParentFragment() != null ? getParentFragment() : getActivity();
            if (host instanceof Listener) {
                ((Listener) host).onUnblockConfirmed();
            }
            dismiss();
        });
        return view;
    }

    private static String firstName(String fullName) {
        if (fullName == null || fullName.trim().isEmpty()) return "";
        return fullName.trim().split("\\s+")[0];
    }
}