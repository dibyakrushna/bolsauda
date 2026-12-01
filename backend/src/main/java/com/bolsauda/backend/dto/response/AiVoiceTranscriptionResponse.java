package com.bolsauda.backend.dto.response;

public class AiVoiceTranscriptionResponse {

    private String text;
    private String detectedLanguage;
    private String provider;

    public AiVoiceTranscriptionResponse() {
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    public String getDetectedLanguage() {
        return detectedLanguage;
    }

    public void setDetectedLanguage(String detectedLanguage) {
        this.detectedLanguage = detectedLanguage;
    }

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }
}
