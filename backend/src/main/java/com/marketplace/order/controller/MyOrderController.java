package com.marketplace.order.controller;

import com.marketplace.order.dto.MyOrderResponse;
import com.marketplace.order.dto.OrderParty;
import com.marketplace.order.service.MyOrderService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class MyOrderController {

    private final MyOrderService myOrderService;

    public MyOrderController(MyOrderService myOrderService) {
        this.myOrderService = myOrderService;
    }

    @GetMapping("/mine")
    public List<MyOrderResponse> list(
            Authentication authentication,
            @RequestParam(defaultValue = "BUYER") OrderParty party
    ) {
        return myOrderService.list(authentication.getName(), party);
    }
}
