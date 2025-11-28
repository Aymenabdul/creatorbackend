package com.analytics.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Data;
import lombok.ToString;
import java.time.LocalDateTime;

@Entity
@Table(name = "ai_feedback")
@Data
public class AiFeedback {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(columnDefinition = "TEXT")
    private String contentFeedback;

    @Column(columnDefinition = "TEXT")
    private String visualFeedback;

    @Column(columnDefinition = "TEXT")
    private String seoTips;

    private Integer engagementScore;

    @Column(columnDefinition = "TEXT")
    private String engagementAnalysis;

    private LocalDateTime timestamp;

    @OneToOne
    @JoinColumn(name = "video_id", nullable = false)
    @JsonIgnore
    @ToString.Exclude
    private Video video;
}
