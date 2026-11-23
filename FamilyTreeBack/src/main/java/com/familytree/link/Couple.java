package com.familytree.link;

import com.familytree.common.PartialDate;

import jakarta.persistence.*;

@Entity
public class Couple {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long treeId;

    @Column(name = "person1_id", nullable = false)
    private Long person1Id;

    @Column(name = "person2_id", nullable = false)
    private Long person2Id;

    @Enumerated(EnumType.STRING)
    @Column(name = "couple_type", nullable = false)
    private CoupleType type = CoupleType.MARRIAGE;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "year", column = @Column(name = "start_year")),
            @AttributeOverride(name = "month", column = @Column(name = "start_month")),
            @AttributeOverride(name = "day", column = @Column(name = "start_day")),
            @AttributeOverride(name = "approximate", column = @Column(name = "start_approx"))})
    private PartialDate start = PartialDate.empty();
    private String startPlace;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "year", column = @Column(name = "end_year")),
            @AttributeOverride(name = "month", column = @Column(name = "end_month")),
            @AttributeOverride(name = "day", column = @Column(name = "end_day")),
            @AttributeOverride(name = "approximate", column = @Column(name = "end_approx"))})
    private PartialDate end = PartialDate.empty();

    @Enumerated(EnumType.STRING)
    private EndReason endReason;

    protected Couple() {}

    public Couple(Long treeId, Long person1Id, Long person2Id) {
        this.treeId = treeId;
        this.person1Id = person1Id;
        this.person2Id = person2Id;
    }

    public Long getId() { return id; }
    public Long getTreeId() { return treeId; }
    public Long getPerson1Id() { return person1Id; }
    public void setPerson1Id(Long person1Id) { this.person1Id = person1Id; }
    public Long getPerson2Id() { return person2Id; }
    public void setPerson2Id(Long person2Id) { this.person2Id = person2Id; }
    public CoupleType getType() { return type; }
    public void setType(CoupleType type) { this.type = type; }
    public PartialDate getStart() { return start == null ? PartialDate.empty() : start; }
    public void setStart(PartialDate start) { this.start = start; }
    public String getStartPlace() { return startPlace; }
    public void setStartPlace(String startPlace) { this.startPlace = startPlace; }
    public PartialDate getEnd() { return end == null ? PartialDate.empty() : end; }
    public void setEnd(PartialDate end) { this.end = end; }
    public EndReason getEndReason() { return endReason; }
    public void setEndReason(EndReason endReason) { this.endReason = endReason; }
}
