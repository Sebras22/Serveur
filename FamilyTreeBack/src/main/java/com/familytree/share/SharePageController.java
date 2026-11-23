package com.familytree.share;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.HtmlUtils;

@RestController
public class SharePageController {

    private final ShareService shares;
    private final String publicUrl;
    private final String brand;

    public SharePageController(ShareService shares, @Value("${app.public-url}") String publicUrl,
                               @Value("${app.brand-name}") String brand) {
        this.shares = shares;
        this.publicUrl = publicUrl.replaceAll("/+$", "");
        this.brand = brand;
    }

    @GetMapping(value = "/s/{token}", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> page(@PathVariable String token) {
        ShareService.Preview preview = shares.preview(token);
        String target = publicUrl + "/shared/" + HtmlUtils.htmlEscape(token);
        String title = HtmlUtils.htmlEscape(preview.title());
        String description = HtmlUtils.htmlEscape(preview.description());
        String html = """
                <!doctype html>
                <html lang="fr">
                <head>
                <meta charset="utf-8">
                <title>%1$s</title>
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <meta name="description" content="%2$s">
                <meta property="og:type" content="website">
                <meta property="og:site_name" content="%5$s">
                <meta property="og:title" content="%1$s">
                <meta property="og:description" content="%2$s">
                <meta property="og:image" content="%3$s/images/golden.jpg">
                <meta property="og:url" content="%4$s">
                <meta name="twitter:card" content="summary_large_image">
                <meta http-equiv="refresh" content="0;url=%4$s">
                </head>
                <body><p><a href="%4$s">%1$s</a></p></body>
                </html>
                """.formatted(title, description, publicUrl, target, HtmlUtils.htmlEscape(brand));
        return ResponseEntity.status(preview.found() ? HttpStatus.OK : HttpStatus.NOT_FOUND)
                .contentType(MediaType.TEXT_HTML).body(html);
    }
}
