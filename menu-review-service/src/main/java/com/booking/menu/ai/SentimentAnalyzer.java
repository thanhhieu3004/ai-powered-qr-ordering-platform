package com.booking.menu.ai;

import com.booking.menu.domain.Sentiment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.Locale;

/**
 * Phân tích cảm xúc review. Dùng LLM nếu có, ngược lại dùng heuristic theo rating.
 */
@Service
public class SentimentAnalyzer {

    private static final Logger log = LoggerFactory.getLogger(SentimentAnalyzer.class);

    private final ObjectProvider<ChatModel> chatModelProvider;

    public SentimentAnalyzer(ObjectProvider<ChatModel> chatModelProvider) {
        this.chatModelProvider = chatModelProvider;
    }

    public Sentiment analyze(int rating, String comment) {
        ChatModel model = chatModelProvider.getIfAvailable();
        if (model != null && comment != null && !comment.isBlank()) {
            try {
                String answer = model.call("""
                        Phân loại cảm xúc của review nhà hàng sau thành đúng một từ: POSITIVE, NEGATIVE hoặc NEUTRAL.
                        Chỉ trả về từ đó, không giải thích.
                        Rating: %d/5
                        Review: %s
                        """.formatted(rating, comment));
                return parse(answer);
            } catch (Exception ex) {
                log.warn("LLM phân tích sentiment thất bại, dùng heuristic: {}", ex.getMessage());
            }
        }
        return heuristic(rating);
    }

    private Sentiment parse(String answer) {
        if (answer == null) {
            return Sentiment.NEUTRAL;
        }
        String normalized = answer.toUpperCase(Locale.ROOT);
        if (normalized.contains("POSITIVE")) {
            return Sentiment.POSITIVE;
        }
        if (normalized.contains("NEGATIVE")) {
            return Sentiment.NEGATIVE;
        }
        return Sentiment.NEUTRAL;
    }

    private Sentiment heuristic(int rating) {
        if (rating >= 4) {
            return Sentiment.POSITIVE;
        }
        if (rating <= 2) {
            return Sentiment.NEGATIVE;
        }
        return Sentiment.NEUTRAL;
    }
}
