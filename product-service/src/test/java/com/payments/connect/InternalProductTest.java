package com.payments.connect;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.payments.common.Money;
import com.payments.product.ProductService;
import com.payments.support.AbstractServiceTest;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

class InternalProductTest extends AbstractServiceTest {

    @Autowired MockMvc mvc;
    @Autowired ProductService products;

    long book() {
        long id =
                products.register(
                                new ProductService.RegisterCommand(
                                        UUID.randomUUID().toString().substring(0, 13),
                                        "Frog and Toad",
                                        "Arnold Lobel",
                                        2,
                                        Money.of(2000),
                                        Money.of(10000)))
                        .id();
        products.stockIn(id, 1);
        return id;
    }

    @Test
    void 책_정보를_알려_준다() throws Exception {
        mvc.perform(get("/internal/products/" + book()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rentalFee.amount").value(2000));
    }

    @Test
    void 한_권을_잡고_없으면_이유를_알려_준다() throws Exception {
        long id = book();

        mvc.perform(post("/internal/products/" + id + "/reserve")).andExpect(status().isOk());
        mvc.perform(post("/internal/products/" + id + "/reserve"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PRODUCT_OUT_OF_STOCK"));
    }
}
