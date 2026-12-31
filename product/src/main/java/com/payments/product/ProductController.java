package com.payments.product;

import com.payments.common.Money;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ProductController {

    private final ProductService service;
    private final ProductQueryService query;

    ProductController(ProductService service, ProductQueryService query) {
        this.service = service;
        this.query = query;
    }

    @GetMapping("/api/v1/products")
    List<ProductResponse> list(@RequestParam int level) {
        return service.findOnRental(level).stream().map(ProductResponse::from).toList();
    }

    @GetMapping("/api/v1/products/{id}")
    ProductView get(@PathVariable long id) {
        return query.get(id);
    }

    @PostMapping("/api/v1/admin/products")
    @ResponseStatus(HttpStatus.CREATED)
    ProductResponse register(@Valid @RequestBody RegisterRequest r) {
        return ProductResponse.from(
                service.register(
                        new ProductService.RegisterCommand(
                                r.isbn(),
                                r.title(),
                                r.author(),
                                r.level(),
                                Money.of(r.rentalFee()),
                                Money.of(r.deposit()))));
    }

    @PostMapping("/api/v1/admin/products/{id}/stock-in")
    ProductResponse stockIn(@PathVariable long id, @Valid @RequestBody StockInRequest request) {
        return ProductResponse.from(service.stockIn(id, request.count()));
    }

    @PostMapping("/api/v1/admin/products/{id}/stop")
    ProductResponse stop(@PathVariable long id) {
        return ProductResponse.from(service.stopRental(id));
    }

    record RegisterRequest(
            @NotBlank @Size(max = 20) String isbn,
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 100) String author,
            @Min(1) @Max(6) int level,
            @Min(0) long rentalFee,
            @Min(0) long deposit) {}

    record StockInRequest(@Min(1) @Max(100) int count) {}

    record ProductResponse(
            Long id,
            String isbn,
            String title,
            String author,
            int level,
            long rentalFee,
            long deposit,
            int availableCount,
            String status) {
        static ProductResponse from(Product p) {
            return new ProductResponse(
                    p.id(),
                    p.isbn(),
                    p.title(),
                    p.author(),
                    p.level(),
                    p.rentalFee().amount(),
                    p.deposit().amount(),
                    p.availableCount(),
                    p.status().name());
        }
    }
}
