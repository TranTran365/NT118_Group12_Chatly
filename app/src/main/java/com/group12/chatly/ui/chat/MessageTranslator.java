package com.group12.chatly.ui.chat;

import com.google.mlkit.common.model.DownloadConditions;
import com.google.mlkit.nl.languageid.LanguageIdentification;
import com.google.mlkit.nl.translate.TranslateLanguage;
import com.google.mlkit.nl.translate.Translation;
import com.google.mlkit.nl.translate.Translator;
import com.google.mlkit.nl.translate.TranslatorOptions;

import java.util.Locale;

final class MessageTranslator {

    interface Callback {
        void onResult(String translated, String targetName);
        void onError(String message);
    }

    private static final String VI_CHARS =
            "(?is).*[ăâđơưảạằẳẵắặầẩẫấậẻẽẹềểễếệỉịỏọồổỗốộờởỡớợủụừửữứựỳỷỹỵ].*";

    static void translate(String text, Callback cb) {
        LanguageIdentification.getClient().identifyLanguage(text)
                .addOnSuccessListener(code -> run(text, code, cb))
                .addOnFailureListener(e -> cb.onError("Couldn't detect the language"));
    }

    private static void run(String text, String code, Callback cb) {
        // "und" = không đoán được chắc thế, hic
        if ("und".equals(code)) code = text.matches(VI_CHARS) ? "vi" : "en";
        String source = TranslateLanguage.fromLanguageTag(code.split("-")[0]);
        if (source == null) {
            cb.onError("This language isn't supported");
            return;
        }
        String device = TranslateLanguage.fromLanguageTag(Locale.getDefault().getLanguage());
        String preferred = device != null ? device : TranslateLanguage.VIETNAMESE;
        // tin đã đúng ngôn ngữ máy thì dịch sang Anh (hoặc Việt nếu máy để tiếng Anh)
        String target = !preferred.equals(source) ? preferred
                : TranslateLanguage.ENGLISH.equals(source)
                  ? TranslateLanguage.VIETNAMESE : TranslateLanguage.ENGLISH;

        TranslatorOptions options = new TranslatorOptions.Builder()
                .setSourceLanguage(source)
                .setTargetLanguage(target)
                .build();
        Translator translator = Translation.getClient(options);

        DownloadConditions conditions = new DownloadConditions.Builder().build();
        translator.downloadModelIfNeeded(conditions)
                .addOnSuccessListener(v -> translator.translate(text)
                        .addOnSuccessListener(translated -> {
                            String targetName = new Locale(target).getDisplayLanguage();
                            cb.onResult(translated, targetName);
                            translator.close();
                        })
                        .addOnFailureListener(e -> {
                            cb.onError("Translation failed");
                            translator.close();
                        }))
                .addOnFailureListener(e -> {
                    cb.onError("Model download failed. Check internet connection.");
                    translator.close();
                });
    }
}