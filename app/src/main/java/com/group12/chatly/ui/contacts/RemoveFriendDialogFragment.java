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

public class RemoveFriendDialogFragment extends DialogFragment {

    public static final String TAG = "RemoveFriendDialog";
    private static final String ARG_NAME = "arg_name";

    /** Host (Activity) implement để nhận kết quả. */
    public interface Listener {
        void onRemoveConfirmed();
    }

    public static RemoveFriendDialogFragment newInstance(String friendName) {
        RemoveFriendDialogFragment f = new RemoveFriendDialogFragment();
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
        View view = inflater.inflate(R.layout.dialog_block_friend, container, false);

        String name = getArguments() != null ? getArguments().getString(ARG_NAME, "") : "";

        ((ImageView) view.findViewById(R.id.ivBlockIcon)).setImageResource(R.drawable.ic_action_remove);
        ((TextView) view.findViewById(R.id.tvBlockTitle))
                .setText(getString(R.string.remove_dialog_title, name));
        ((TextView) view.findViewById(R.id.tvBlockMessage))
                .setText(getString(R.string.remove_dialog_message, name));
        ((TextView) view.findViewById(R.id.btnBlockConfirm)).setText(R.string.remove_dialog_confirm);

        view.findViewById(R.id.rootBlockDialog).setOnClickListener(v -> dismiss());
        view.findViewById(R.id.btnBlockCancel).setOnClickListener(v -> dismiss());
        view.findViewById(R.id.btnBlockConfirm).setOnClickListener(v -> {
            Object host = getParentFragment() != null ? getParentFragment() : getActivity();
            if (host instanceof Listener) {
                ((Listener) host).onRemoveConfirmed();
            }
            dismiss();
        });
        return view;
    }
}