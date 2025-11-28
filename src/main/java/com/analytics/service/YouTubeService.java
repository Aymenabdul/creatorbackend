package com.analytics.service;

import com.analytics.entity.Video;
import com.analytics.entity.VideoStats;
import com.analytics.repository.VideoRepository;
import com.analytics.repository.VideoStatsRepository;
import com.analytics.repository.ChannelRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class YouTubeService {

    private final VideoRepository videoRepository;
    private final VideoStatsRepository videoStatsRepository;
    private final ChannelRepository channelRepository;
    private final com.analytics.service.AiAnalysisService aiAnalysisService;

    @Value("${youtube.api.key}")
    private String apiKey;

    private final RestTemplate restTemplate = new RestTemplate();

    public void fetchAndSaveVideoStats(Video video) {
        String url = "https://www.googleapis.com/youtube/v3/videos?part=statistics,snippet&id=" + video.getYoutubeId()
                + "&key=" + apiKey;

        try {
            YouTubeResponse response = restTemplate.getForObject(url, YouTubeResponse.class);

            if (response != null && response.getItems() != null && !response.getItems().isEmpty()) {
                YouTubeResponse.Item item = response.getItems().get(0);
                YouTubeResponse.Statistics statsData = item.getStatistics();

                VideoStats stats = new VideoStats();
                stats.setVideo(video);
                stats.setViewCount(Long.parseLong(statsData.getViewCount()));
                stats.setLikeCount(Long.parseLong(statsData.getLikeCount()));
                stats.setCommentCount(Long.parseLong(statsData.getCommentCount()));

                // Note: YouTube API doesn't provide sentiment directly.
                // We would need to fetch comments and analyze them.
                // For now, we'll simulate sentiment based on like/view ratio or keep it 0.
                stats.setPositiveComments(0);
                stats.setNegativeComments(0);

                stats.setTimestamp(LocalDateTime.now());
                videoStatsRepository.save(stats);

                video.setTitle(item.getSnippet().getTitle());
                video.setThumbnail(item.getSnippet().getThumbnails().getHigh().getUrl());
                video.setLastUpdated(LocalDateTime.now());
                videoRepository.save(video);
            }
        } catch (Exception e) {
            System.err.println("Error fetching YouTube stats: " + e.getMessage());
        }
    }

    public Video addVideo(String url) {
        return addVideo(url, null);
    }

    public Video addVideo(String url, com.analytics.entity.Channel channel) {
        String videoId = extractVideoId(url);

        Optional<Video> existing = videoRepository.findByYoutubeId(videoId);
        if (existing.isPresent()) {
            Video video = existing.get();
            if (channel != null && video.getChannel() == null) {
                video.setChannel(channel);
                videoRepository.save(video);
            }
            return video;
        }

        Video video = new Video();
        video.setUrl(url);
        video.setYoutubeId(videoId);
        video.setLastUpdated(LocalDateTime.now());
        if (channel != null) {
            video.setChannel(channel);
        }

        // Initial fetch to populate title/thumbnail and generate AI feedback
        video = videoRepository.save(video);
        fetchAndSaveVideoStats(video);
        // Generate AI feedback for the newly added video (if not already present)
        aiAnalysisService.generateFeedback(video);

        return video;
    }

    private String extractVideoId(String url) {
        if (url.contains("v=")) {
            return url.substring(url.lastIndexOf("v=") + 2);
        } else if (url.contains("youtu.be/")) {
            return url.substring(url.lastIndexOf("youtu.be/") + 9);
        }
        return url; // Fallback
    }

    public String syncChannelVideos(String channelId) {
        try {
            // 1. Get Channel Details
            String channelUrl = "https://www.googleapis.com/youtube/v3/channels?part=snippet,contentDetails&id="
                    + channelId + "&key=" + apiKey;
            ChannelResponse channelResponse = restTemplate.getForObject(channelUrl, ChannelResponse.class);

            if (channelResponse == null || channelResponse.getItems() == null || channelResponse.getItems().isEmpty()) {
                return "Channel not found or no videos available.";
            }

            // 2. Save or update channel entity
            com.analytics.entity.Channel channelEntity = channelRepository.findByChannelId(channelId)
                    .orElseGet(() -> new com.analytics.entity.Channel());
            channelEntity.setChannelId(channelId);
            channelEntity.setChannelName(channelResponse.getItems().get(0).getSnippet() != null
                    ? channelResponse.getItems().get(0).getSnippet().getTitle()
                    : "Unknown Channel");
            channelEntity.setLastSynced(LocalDateTime.now());
            if (channelEntity.getCreatedAt() == null) {
                channelEntity.setCreatedAt(LocalDateTime.now());
            }
            channelRepository.save(channelEntity);

            // 3. Get uploads playlist ID
            String uploadsPlaylistId = channelResponse.getItems().get(0).getContentDetails().getRelatedPlaylists()
                    .getUploads();
            String playlistUrl = "https://www.googleapis.com/youtube/v3/playlistItems?part=snippet&playlistId="
                    + uploadsPlaylistId + "&maxResults=50&key=" + apiKey;
            PlaylistItemsResponse playlistResponse = restTemplate.getForObject(playlistUrl,
                    PlaylistItemsResponse.class);

            if (playlistResponse == null || playlistResponse.getItems() == null) {
                return "No videos found in playlist.";
            }

            int syncedCount = 0;
            for (PlaylistItemsResponse.Item item : playlistResponse.getItems()) {
                String videoId = item.getSnippet().getResourceId().getVideoId();
                String videoUrl = "https://www.youtube.com/watch?v=" + videoId;
                Video video = addVideo(videoUrl, channelEntity);
                // Ensure stats are up‑to‑date for existing videos
                fetchAndSaveVideoStats(video);
                // Generate AI feedback for the video (if not already present)
                aiAnalysisService.generateFeedback(video);
                syncedCount++;
                System.out.println("Synced video: " + video.getTitle());
            }
            return "Successfully synced " + syncedCount + " videos from channel.";
        } catch (Exception e) {
            System.err.println("Error syncing channel: " + e.getMessage());
            e.printStackTrace();
            throw new RuntimeException("Failed to sync channel: " + e.getMessage());
        }
    }

    // Inner classes for JSON mapping
    @lombok.Data
    public static class ChannelResponse {
        private List<Item> items;

        @lombok.Data
        public static class Item {
            private ContentDetails contentDetails;
            private Snippet snippet;
        }

        @lombok.Data
        public static class Snippet {
            private String title;
        }

        @lombok.Data
        public static class ContentDetails {
            private RelatedPlaylists relatedPlaylists;
        }

        @lombok.Data
        public static class RelatedPlaylists {
            private String uploads;
        }
    }

    @lombok.Data
    public static class PlaylistItemsResponse {
        private List<Item> items;

        @lombok.Data
        public static class Item {
            private Snippet snippet;
        }

        @lombok.Data
        public static class Snippet {
            private ResourceId resourceId;
        }

        @lombok.Data
        public static class ResourceId {
            private String videoId;
        }
    }

    @lombok.Data
    public static class YouTubeResponse {
        private List<Item> items;

        @lombok.Data
        public static class Item {
            private Snippet snippet;
            private Statistics statistics;
        }

        @lombok.Data
        public static class Snippet {
            private String title;
            private Thumbnails thumbnails;
        }

        @lombok.Data
        public static class Thumbnails {
            private Thumbnail high;
        }

        @lombok.Data
        public static class Thumbnail {
            private String url;
        }

        @lombok.Data
        public static class Statistics {
            private String viewCount;
            private String likeCount;
            private String commentCount;
        }
    }
}
