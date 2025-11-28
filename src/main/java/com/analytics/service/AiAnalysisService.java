package com.analytics.service;

import com.analytics.entity.AiFeedback;
import com.analytics.entity.Video;
import com.analytics.repository.AiFeedbackRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class AiAnalysisService {

    private final AiFeedbackRepository aiFeedbackRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${ai.api.key}")
    private String apiKey;

    @org.springframework.scheduling.annotation.Async
    public void generateFeedback(Video video) {
        // If AI feedback already exists for this video, skip generating again
        if (video.getAiFeedback() != null) {
            System.out.println("AI feedback already exists for video: " + video.getTitle() + ". Skipping generation.");
            return;
        }

        String url = "https://generativelanguage.googleapis.com/v1/models/gemini-2.5-flash:generateContent?key="
                + apiKey;

        // Build detailed stats context
        String statsContext = "No stats available yet";
        if (video.getStats() != null && !video.getStats().isEmpty()) {
            var latestStats = video.getStats().get(video.getStats().size() - 1);
            statsContext = String.format(
                    "Views: %d, Likes: %d, Comments: %d, Positive Sentiment: %d, Negative Sentiment: %d",
                    latestStats.getViewCount(),
                    latestStats.getLikeCount(),
                    latestStats.getCommentCount(),
                    latestStats.getPositiveComments(),
                    latestStats.getNegativeComments());
        }

        String prompt = String.format(
                "You are an expert YouTube content analyst with deep knowledge across all genres (music, education, vlogging, science, gaming, etc.).\n\n"
                        +
                        "ANALYZE THIS SPECIFIC VIDEO BY WATCHING IT:\n" +
                        "Title: \"%s\"\n" +
                        "Video URL: %s\n" +
                        "Current Performance: %s\n\n" +
                        "YOUR TASK:\n" +
                        "1. Watch and analyze the actual video content\n" +
                        "2. Identify the genre/niche (music, education, commentary, science, vlog, etc.)\n" +
                        "3. Provide SPECIFIC, ACTIONABLE feedback tailored to that genre\n\n" +
                        "ANALYZE THESE DEEP CONTENT ELEMENTS:\n" +
                        "🧠 **Viewer Psychology & Retention:**\n" +
                        "   - **The Hook:** Analyze the first 0-10 seconds. Did they grab attention immediately? How?\n"
                        +
                        "   - **Pacing:** Is the video too slow/fast? Does it drag in the middle?\n" +
                        "   - **Retention:** Where would a viewer likely click off? Why?\n\n" +
                        "🗣️ **Storytelling & Delivery (Crucial):**\n" +
                        "   - **Voice & Personality:** Are they monotone or engaging? Do they use voice modulation to emphasize points?\n"
                        +
                        "   - **Narrative Structure:** Is there a clear beginning, middle, and end? Or is it rambling?\n"
                        +
                        "   - **Clarity:** How well are they conveying the topic? Is it confusing?\n\n" +
                        "🎬 **Production & Technical:**\n" +
                        "   - **Visuals:** Lighting/Camera is secondary. Focus on: Do the visuals SUPPORT the story? (e.g. B-roll matching words)\n"
                        +
                        "   - **Audio:** Is the mix balanced? Is the music distracting?\n\n" +
                        "PROVIDE FEEDBACK IN 3 SECTIONS:\n\n" +
                        "1. **Content & Storytelling Analysis** (contentFeedback):\n" +
                        "   - Focus on the SCRIPT, FLOW, and HOOK.\n" +
                        "   - Critique the creator's ability to explain/entertain.\n" +
                        "   - Example: \"The intro was too long (30s). You buried the lead. Start with the result first to hook viewers.\"\n\n"
                        +
                        "2. **Presentation & Delivery** (visualFeedback):\n" +
                        "   - Focus on the CREATOR'S PERFORMANCE and EDITING choices.\n" +
                        "   - Analyze voice energy, eye contact, and editing rhythm.\n" +
                        "   - Example: \"Your delivery is a bit monotone. Try varying your pitch when revealing key facts to keep interest.\"\n\n"
                        +
                        "3. **Optimization for Reach** (seoTips):\n" +
                        "   - Title/Thumbnail/Keywords as before.\n\n" +
                        "4. **Engagement Score** (engagementScore):\n" +
                        "   - First, IDENTIFY the genre (Gaming, Cooking, Music, Trading, Education, Science, Vlog, etc.)\n"
                        +
                        "   - Rate 0-100 based on standards FOR THAT SPECIFIC GENRE:\n" +
                        "     * Cooking: Appetizing visuals, clear instructions, pacing\n" +
                        "     * Gaming: Energy, editing, commentary, skill\n" +
                        "     * Music: Audio quality, vibe, visual accompaniment\n" +
                        "     * Education/Science: Clarity, accuracy, visual aids, delivery\n" +
                        "     * Trading/Finance: Data accuracy, clear charts, trustworthiness\n" +
                        "   - Provide a single integer value\n\n" +
                        "5. **Engagement Analysis** (engagementAnalysis):\n" +
                        "   - Start by stating: \"Genre: [Identified Genre]\"\n" +
                        "   - Explain the score based on genre expectations\n" +
                        "   - Example: \"Genre: Cooking. Score: 85. The close-up shots of the food are excellent...\"\n\n"
                        +
                        "Format as JSON with keys: contentFeedback, visualFeedback, seoTips, engagementScore, engagementAnalysis.\n"
                        +
                        "For lists (like improvements), use JSON arrays of strings.\n" +
                        "Do NOT number the items in the JSON (e.g. use [\"Item 1\", \"Item 2\"] NOT [1. Item 1, 2. Item 2]).\n"
                        +
                        "Return ONLY valid JSON (no markdown).",
                video.getTitle(),
                video.getUrl(),
                statsContext);

        try {
            // Create request body
            GeminiRequest request = new GeminiRequest();

            // Create part with text prompt
            java.util.List<GeminiRequest.Part> parts = new java.util.ArrayList<>();
            GeminiRequest.Part textPart = new GeminiRequest.Part();
            textPart.setText(prompt);
            parts.add(textPart);

            request.setContents(java.util.Collections.singletonList(
                    new GeminiRequest.Content(parts)));

            org.springframework.web.client.RestTemplate restTemplate = new org.springframework.web.client.RestTemplate();
            GeminiResponse response = restTemplate.postForObject(url, request, GeminiResponse.class);

            if (response != null && response.getCandidates() != null && !response.getCandidates().isEmpty()) {
                String text = response.getCandidates().get(0).getContent().getParts().get(0).getText();

                System.out.println("========== RAW AI RESPONSE ==========");
                System.out.println(text);
                System.out.println("====================================");

                // Remove markdown code blocks if present
                text = text.trim();
                if (text.startsWith("```json")) {
                    text = text.substring(7); // Remove ```json
                }
                if (text.startsWith("```")) {
                    text = text.substring(3); // Remove ```
                }
                if (text.endsWith("```")) {
                    text = text.substring(0, text.length() - 3); // Remove trailing ```
                }
                text = text.trim();

                System.out.println("========== CLEANED TEXT ==========");
                System.out.println(text);
                System.out.println("==================================");

                // Check if feedback already exists for this video
                AiFeedback feedback = video.getAiFeedback();
                if (feedback == null) {
                    feedback = new AiFeedback();
                    feedback.setVideo(video);
                    video.setAiFeedback(feedback); // Maintain bidirectional consistency
                }

                try {
                    // Parse JSON response
                    JsonNode jsonNode = objectMapper.readTree(text);

                    System.out.println("========== JSON PARSED SUCCESSFULLY ==========");
                    System.out.println("Has contentFeedback: " + jsonNode.has("contentFeedback"));
                    System.out.println("Has visualFeedback: " + jsonNode.has("visualFeedback"));
                    System.out.println("Has seoTips: " + jsonNode.has("seoTips"));
                    System.out.println("Has engagementScore: " + jsonNode.has("engagementScore"));

                    // Extract and format the feedback - handle nested objects
                    String contentFeedback = "No content feedback available";
                    String visualFeedback = "No visual feedback available";
                    String seoTips = "No SEO tips available";

                    if (jsonNode.has("contentFeedback")) {
                        JsonNode contentNode = jsonNode.get("contentFeedback");
                        contentFeedback = contentNode.isTextual()
                                ? contentNode.asText()
                                : formatNestedJson(contentNode);
                    }

                    if (jsonNode.has("visualFeedback")) {
                        JsonNode visualNode = jsonNode.get("visualFeedback");
                        visualFeedback = visualNode.isTextual()
                                ? visualNode.asText()
                                : formatNestedJson(visualNode);
                    }

                    if (jsonNode.has("seoTips")) {
                        JsonNode seoNode = jsonNode.get("seoTips");
                        seoTips = seoNode.isTextual()
                                ? seoNode.asText()
                                : formatNestedJson(seoNode);
                    }

                    // Extract Engagement Score and Analysis
                    if (jsonNode.has("engagementScore")) {
                        feedback.setEngagementScore(jsonNode.get("engagementScore").asInt());
                    } else {
                        feedback.setEngagementScore(0);
                    }

                    if (jsonNode.has("engagementAnalysis")) {
                        feedback.setEngagementAnalysis(jsonNode.get("engagementAnalysis").asText());
                    } else {
                        feedback.setEngagementAnalysis("No engagement analysis available.");
                    }

                    feedback.setContentFeedback(contentFeedback);
                    feedback.setVisualFeedback(visualFeedback);
                    feedback.setSeoTips(seoTips);

                    System.out.println("========== FEEDBACK VALUES ==========");
                    System.out.println("Content length: " + feedback.getContentFeedback().length());
                    System.out.println("Visual length: " + feedback.getVisualFeedback().length());
                    System.out.println("SEO length: " + feedback.getSeoTips().length());
                    System.out.println("Engagement Score: " + feedback.getEngagementScore());
                    System.out.println("=====================================");

                } catch (Exception parseException) {
                    System.err.println("Error parsing JSON response: " + parseException.getMessage());
                    parseException.printStackTrace();
                    // Fallback: store the raw text in contentFeedback
                    feedback.setContentFeedback(text);
                    feedback.setVisualFeedback("Unable to parse AI response");
                    feedback.setSeoTips("Unable to parse AI response");
                }

                feedback.setTimestamp(LocalDateTime.now());
                aiFeedbackRepository.save(feedback);
                System.out.println("Feedback saved to database for video: " + video.getTitle());
            } else {
                System.err.println("No response or empty candidates from Gemini API");
            }
        } catch (Exception e) {
            System.err.println("Error generating AI feedback: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * Helper method to format nested JSON objects into readable text
     */
    private String formatNestedJson(JsonNode node) {
        StringBuilder result = new StringBuilder();

        if (node.isArray()) {
            int index = 1;
            for (JsonNode item : node) {
                if (item.isObject()) {
                    // For objects in array, try to find specific fields or just format the whole
                    // object
                    if (item.has("point")) {
                        result.append(item.get("point").asText()).append(". ");
                    } else {
                        result.append(index++).append(". ");
                    }

                    // Format the rest of the object fields
                    if (item.has("analysis"))
                        result.append("**Analysis:** ").append(item.get("analysis").asText()).append("\n");
                    if (item.has("rating"))
                        result.append("   **Rating:** ").append(item.get("rating").asText()).append("\n");
                    if (item.has("improvement"))
                        result.append("   **Improvement:** ").append(item.get("improvement").asText()).append("\n");
                    if (item.has("suggestion"))
                        result.append("**Suggestion:** ").append(item.get("suggestion").asText()).append("\n");

                    // If it has other fields not covered above, use recursive formatting
                    // (Simplified to avoid duplication, but ensures we get data)
                    if (!item.has("analysis") && !item.has("suggestion")) {
                        result.append(formatNestedJson(item));
                    }
                    result.append("\n");
                } else {
                    result.append(index++).append(". ").append(item.asText()).append("\n");
                }
            }
        } else if (node.isObject()) {
            node.fields().forEachRemaining(entry -> {
                String key = entry.getKey();
                JsonNode value = entry.getValue();

                // Skip internal fields we might have handled manually if we were recursing
                if (key.equals("point"))
                    return;

                // Capitalize and format the key
                String formattedKey = key.substring(0, 1).toUpperCase() + key.substring(1);
                formattedKey = formattedKey.replaceAll("([a-z])([A-Z])", "$1 $2");

                if (value.isTextual()) {
                    result.append(formattedKey).append(": ").append(value.asText()).append("\n\n");
                } else if (value.isArray()) {
                    result.append(formattedKey).append(":\n");
                    result.append(formatNestedJson(value)); // Recurse for nested arrays
                    result.append("\n");
                } else if (value.isObject()) {
                    result.append(formattedKey).append(":\n");
                    result.append(formatNestedJson(value));
                }
            });
        } else if (node.isTextual()) {
            result.append(node.asText());
        }

        return result.toString().trim();
    }

    @lombok.Data
    public static class GeminiRequest {
        private java.util.List<Content> contents;

        @lombok.Data
        @lombok.AllArgsConstructor
        @lombok.NoArgsConstructor
        public static class Content {
            private java.util.List<Part> parts;
        }

        @lombok.Data
        @lombok.AllArgsConstructor
        @lombok.NoArgsConstructor
        public static class Part {
            private String text;
        }
    }

    @lombok.Data
    public static class GeminiResponse {
        private java.util.List<Candidate> candidates;

        @lombok.Data
        public static class Candidate {
            private Content content;
        }

        @lombok.Data
        public static class Content {
            private java.util.List<Part> parts;
        }

        @lombok.Data
        public static class Part {
            private String text;
        }
    }
}
