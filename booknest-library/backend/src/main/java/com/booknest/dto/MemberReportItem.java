package com.booknest.dto;

public class MemberReportItem {
  private Long memberId;
  private String memberName;
  private int returnedCount;
  private int lateCount;
  private int totalFine;

  public MemberReportItem(Long memberId, String memberName, int returnedCount, int lateCount, int totalFine) {
    this.memberId = memberId;
    this.memberName = memberName;
    this.returnedCount = returnedCount;
    this.lateCount = lateCount;
    this.totalFine = totalFine;
  }

  public Long getMemberId() { return memberId; }
  public String getMemberName() { return memberName; }
  public int getReturnedCount() { return returnedCount; }
  public int getLateCount() { return lateCount; }
  public int getTotalFine() { return totalFine; }
}
