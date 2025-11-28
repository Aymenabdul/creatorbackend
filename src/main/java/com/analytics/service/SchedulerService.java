package com.analytics.service;

import com.analytics.entity.Channel;
import com.analytics.entity.Video;
import com.analytics.repository.ChannelRepository;
import com.analytics.repository.VideoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SchedulerService {

    private final VideoRepository videoRepository;
    private final ChannelRepository channelRepository;
    private final YouTubeService youTubeService;
    private final AiAnalysisService aiAnalysisService;

    // Trigger a sync of all channels when the application starts
    @EventListener(ApplicationReadyEvent.class)
    public void onStartupSync() {
        syncAllChannels();
    }

    // Sync all channels hourly to fetch newly uploaded videos
    @Scheduled(cron = "0 59 23 * * *", zone = "Asia/Kolkata")
    @Transactional
    public void syncAllChannels() {
        List<Channel> channels = channelRepository.findAll();
        for (Channel channel : channels) {
            youTubeService.syncChannelVideos(channel.getChannelId());
        }
    }

    // Run every hour (can be made configurable)
    @Scheduled(fixedRate = 3600000)
    @Transactional
    public void updateVideoStats() {
        List<Video> videos = videoRepository.findAll();
        for (Video video : videos) {
            youTubeService.fetchAndSaveVideoStats(video);
            // Optionally run AI analysis less frequently or on demand
            aiAnalysisService.generateFeedback(video);
        }
    }

    // Run daily at 11:59 PM to fetch like/view/share counts
    @Scheduled(cron = "0 59 23 * * *", zone = "Asia/Kolkata")
    @Transactional
    public void updateDailyVideoStats() {
        List<Video> videos = videoRepository.findAll();
        for (Video video : videos) {
            youTubeService.fetchAndSaveVideoStats(video);
        }
    }
}
