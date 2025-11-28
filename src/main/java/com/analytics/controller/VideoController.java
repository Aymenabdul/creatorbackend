package com.analytics.controller;

import com.analytics.entity.Video;
import com.analytics.entity.Channel;
import com.analytics.repository.VideoRepository;
import com.analytics.repository.ChannelRepository;
import com.analytics.service.YouTubeService;
import com.analytics.service.AiAnalysisService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/videos")
@RequiredArgsConstructor
public class VideoController {

    private final VideoRepository videoRepository;
    private final ChannelRepository channelRepository;
    private final YouTubeService youTubeService;
    private final AiAnalysisService aiAnalysisService;

    @GetMapping
    public ResponseEntity<List<Video>> getAllVideos() {
        // Sync all channels to fetch any newly uploaded videos before returning list
        List<Channel> channels = channelRepository.findAll();
        for (Channel channel : channels) {
            youTubeService.syncChannelVideos(channel.getChannelId());
        }
        return ResponseEntity.ok(videoRepository.findAll());
    }

    @PostMapping
    public ResponseEntity<Video> addVideo(@RequestParam String url) {
        Video video = youTubeService.addVideo(url);
        // Generate AI feedback immediately after adding
        aiAnalysisService.generateFeedback(video);
        return ResponseEntity.ok(video);
    }

    @PostMapping("/sync")
    public ResponseEntity<String> syncVideos(@RequestParam String channelId) {
        String result = youTubeService.syncChannelVideos(channelId);

        // Generate AI feedback for videos that don't have it
        List<Video> allVideos = videoRepository.findAll();
        int feedbackCount = 0;
        for (Video video : allVideos) {
            if (video.getAiFeedback() == null) {
                aiAnalysisService.generateFeedback(video);
                feedbackCount++;
            }
        }

        return ResponseEntity.ok(result + " Generated AI feedback for " + feedbackCount + " videos.");
    }

    @GetMapping("/{id}")
    public ResponseEntity<Video> getVideo(@PathVariable Long id) {
        return videoRepository.findById(id)
                .map(video -> {
                    if (video.getAiFeedback() != null) {
                        System.out.println("Returning video with feedback ID: " + video.getAiFeedback().getId());
                    } else {
                        System.out.println("Returning video with NO feedback");
                    }
                    return ResponseEntity.ok(video);
                })
                .orElse(ResponseEntity.notFound().build());
    }
}
