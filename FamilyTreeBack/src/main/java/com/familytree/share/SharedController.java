package com.familytree.share;

import com.familytree.config.ClientIp;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/shared/{token}")
public class SharedController {

    private final ShareService shares;
    private final ClientIp clientIp;

    public SharedController(ShareService shares, ClientIp clientIp) {
        this.shares = shares;
        this.clientIp = clientIp;
    }

    @GetMapping
    public SharedTree view(@PathVariable String token,
                           @RequestHeader(value = "X-Share-Password", required = false) String password,
                           HttpServletRequest request) {
        return shares.view(token, password, clientIp.resolve(request));
    }
}
