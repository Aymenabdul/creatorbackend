package com.analytics.repository;

import com.analytics.entity.Video;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface VideoRepository extends JpaRepository<Video, Long> {
    Optional<Video> findByYoutubeId(String youtubeId);

    java.util.List<Video> findByChannelId(Long channelId);
}
