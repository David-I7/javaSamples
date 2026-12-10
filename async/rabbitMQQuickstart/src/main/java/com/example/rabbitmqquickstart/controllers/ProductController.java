package com.example.rabbitmqquickstart.controllers;

import com.example.rabbitmqquickstart.dto.ProductView;
import com.example.rabbitmqquickstart.services.ProductService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public List<ProductView> listProducts() {
        return productService.getAllProducts();
    }
}
