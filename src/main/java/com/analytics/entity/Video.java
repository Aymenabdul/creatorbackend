package com.analytics.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "videos")
@Data
public class Video {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String youtubeId;

    @Column(nullable = false)
    private String url;

    private String title;
    private String thumbnail;

    private LocalDateTime lastUpdated;

    @OneToMany(mappedBy = "video", cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    private List<VideoStats> stats;

    @OneToOne(mappedBy = "video", cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    private AiFeedback aiFeedback;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "channel_id")
    @com.fasterxml.jackson.annotation.JsonBackReference
    private Channel channel;
}
