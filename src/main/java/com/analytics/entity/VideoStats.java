package com.analytics.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Data;
import lombok.ToString;
import java.time.LocalDateTime;

@Entity
@Table(name = "video_stats")
@Data
public class VideoStats {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private long viewCount;
    private long likeCount;
    private long commentCount;

    private int positiveComments;
    private int negativeComments;

    private LocalDateTime timestamp;

    @ManyToOne
    @JoinColumn(name = "video_id", nullable = false)
    @JsonIgnore
    @ToString.Exclude
    private Video video;
}
