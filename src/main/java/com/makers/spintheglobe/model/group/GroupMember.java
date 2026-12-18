package com.makers.spintheglobe.model.group;

import com.makers.spintheglobe.model.User;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "group_members")
public class GroupMember {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "group_id")
    private TripGroup group;

    @ManyToOne
    @JoinColumn(name = "user_id")
    private User user;

    private String role;   // "OWNER" or "MEMBER"

    @Column(name = "joined_at", insertable = false, updatable = false)
    private LocalDateTime joinedAt;

    @Column(name = "left_at")
    private LocalDateTime leftAt;

    @ManyToOne
    @JoinColumn(name = "removed_by")
    private User removedBy;   // null if they left by themselves
}