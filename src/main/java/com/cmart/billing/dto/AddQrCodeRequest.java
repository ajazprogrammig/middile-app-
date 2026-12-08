package com.cmart.billing.dto;

import com.fasterxml.jackson.annotation.JsonAlias;

public class AddQrCodeRequest {

    @JsonAlias({"qrCode", "qr_code", "productId", "product_id"})
    private String q_rcode;

    @JsonAlias({"dateTime"})
    private Long date_time;

    private Integer status;

    @JsonAlias({"userId"})
    private Long userid;

    public String getQ_rcode() {
        return q_rcode;
    }

    public void setQ_rcode(String q_rcode) {
        this.q_rcode = q_rcode;
    }

    public Long getDate_time() {
        return date_time;
    }

    public void setDate_time(Long date_time) {
        this.date_time = date_time;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public Long getUserid() {
        return userid;
    }

    public void setUserid(Long userid) {
        this.userid = userid;
    }
}