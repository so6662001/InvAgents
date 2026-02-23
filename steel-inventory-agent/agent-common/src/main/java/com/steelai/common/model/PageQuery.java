package com.steelai.common.model;

import lombok.Data;

@Data
public class PageQuery {
    private int page = 1;
    private int size = 20;
    private String keyword;
}
