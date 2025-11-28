package com.analytics.repository;

import com.analytics.entity.VideoStats;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VideoStatsRepository extends JpaRepository<VideoStats, Long> {
}
