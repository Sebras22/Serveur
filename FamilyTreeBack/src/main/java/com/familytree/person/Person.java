package com.familytree.person;

import com.familytree.common.PartialDate;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
public class Person {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long treeId;

    @Column(nullable = false)
    private String firstName;
    private String middleNames;

    @Column(nullable = false)
    private String lastName;
    private String birthName;
    private String nickname;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Sex sex = Sex.UNKNOWN;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "year", column = @Column(name = "birth_year")),
            @AttributeOverride(name = "month", column = @Column(name = "birth_month")),
            @AttributeOverride(name = "day", column = @Column(name = "birth_day")),
            @AttributeOverride(name = "approximate", column = @Column(name = "birth_approx"))})
    private PartialDate birth = PartialDate.empty();
    private String birthPlace;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "year", column = @Column(name = "death_year")),
            @AttributeOverride(name = "month", column = @Column(name = "death_month")),
            @AttributeOverride(name = "day", column = @Column(name = "death_day")),
            @AttributeOverride(name = "approximate", column = @Column(name = "death_approx"))})
    private PartialDate death = PartialDate.empty();
    private String deathPlace;

    @Column(nullable = false)
    private boolean deceased;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BirthKind birthKind = BirthKind.LIVE;
    private String twinGroup;

    private String occupation;

    @Column(columnDefinition = "TEXT")
    private String biography;
    private String source;

    @Enumerated(EnumType.STRING)
    private Reliability sourceReliability;

    private Instant deletedAt;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    @PreUpdate
    void touch() {
        updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Long getTreeId() { return treeId; }
    public void setTreeId(Long treeId) { this.treeId = treeId; }
    public String getFirstName() { return firstName; }
    public void setFirstName(String firstName) { this.firstName = firstName; }
    public String getMiddleNames() { return middleNames; }
    public void setMiddleNames(String middleNames) { this.middleNames = middleNames; }
    public String getLastName() { return lastName; }
    public void setLastName(String lastName) { this.lastName = lastName; }
    public String getBirthName() { return birthName; }
    public void setBirthName(String birthName) { this.birthName = birthName; }
    public String getNickname() { return nickname; }
    public void setNickname(String nickname) { this.nickname = nickname; }
    public Sex getSex() { return sex; }
    public void setSex(Sex sex) { this.sex = sex; }
    public PartialDate getBirth() { return birth == null ? PartialDate.empty() : birth; }
    public void setBirth(PartialDate birth) { this.birth = birth; }
    public String getBirthPlace() { return birthPlace; }
    public void setBirthPlace(String birthPlace) { this.birthPlace = birthPlace; }
    public PartialDate getDeath() { return death == null ? PartialDate.empty() : death; }
    public void setDeath(PartialDate death) { this.death = death; }
    public String getDeathPlace() { return deathPlace; }
    public void setDeathPlace(String deathPlace) { this.deathPlace = deathPlace; }
    public boolean isDeceased() { return deceased; }
    public void setDeceased(boolean deceased) { this.deceased = deceased; }
    public BirthKind getBirthKind() { return birthKind; }
    public void setBirthKind(BirthKind birthKind) { this.birthKind = birthKind; }
    public String getTwinGroup() { return twinGroup; }
    public void setTwinGroup(String twinGroup) { this.twinGroup = twinGroup; }
    public String getOccupation() { return occupation; }
    public void setOccupation(String occupation) { this.occupation = occupation; }
    public String getBiography() { return biography; }
    public void setBiography(String biography) { this.biography = biography; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public Reliability getSourceReliability() { return sourceReliability; }
    public void setSourceReliability(Reliability sourceReliability) { this.sourceReliability = sourceReliability; }
    public Instant getDeletedAt() { return deletedAt; }
    public void setDeletedAt(Instant deletedAt) { this.deletedAt = deletedAt; }
}
