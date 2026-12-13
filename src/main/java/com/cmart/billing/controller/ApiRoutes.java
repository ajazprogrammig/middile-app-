package com.cmart.billing.controller;

import java.util.List;

public final class ApiRoutes {

    private ApiRoutes() {}

    // Page routes
    public static final String ROUTE_ROOT = "/";
    public static final String ROUTE_WELCOME = "/welcome";
    public static final String ROUTE_WELCOME_HTML = "/welcome.html";
    public static final String ROUTE_QRCODE = "/qrcode";
    public static final String ROUTE_GET_PRODUCT = "/get-product";
    public static final String ROUTE_GET_PRODUCT_HTML = "/get-product.html";
    public static final String ROUTE_PRODUCTS_PAGE = "/products";
    public static final String ROUTE_SUPPLIERS = "/suppliers";

    public static final List<String> WORKSPACE_PAGES = List.of(
            "/categories", "/brands", "/locations", "/users", "/reports"
    );

    // Session keys
    public static final String SESSION_USER_KEY = "LOGGED_IN_USER";
    public static final String SESSION_TOKEN_HEADER = "X-Session-Token";
    public static final String SESSION_TOKEN_COOKIE = "CMART_SESSION_TOKEN";

    // Auth routes
    public static final String API_AUTH_BASE = "/api/auth";
    public static final String API_AUTH_LOGIN = "/api/auth/login";
    public static final String API_AUTH_LOGOUT = "/api/auth/logout";
    public static final String API_AUTH_SESSION = "/api/auth/session";

    // Master & Billing routes
    public static final String API_PRODUCTS = "/api/products";
    public static final String API_PRODUCTS_SEARCH = "/api/products/search";
    public static final String API_SALES = "/api/sales";
    public static final String API_SALES_CREATE = "/api/sales/create";
    public static final String API_ADD_QRCODE = "/api/add-qrcode";
    public static final String API_ADD_BATCH = "/api/add-batch";
    public static final String API_BATCHES = "/api/batches";
}