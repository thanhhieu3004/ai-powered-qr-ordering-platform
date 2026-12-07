package com.booking.menu.grpc;

import com.booking.menu.domain.Dish;
import com.booking.menu.repository.DishRepository;
import com.booking.menu.service.PromoStockService;
import com.booking.menu.service.RagSearchService;
import io.grpc.stub.StreamObserver;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

/**
 * Cài đặt gRPC {@code MenuService} phục vụ booking-order-service.
 */
@Component
public class MenuGrpcService extends MenuServiceGrpc.MenuServiceImplBase {

    private final DishRepository dishRepository;
    private final PromoStockService promoStockService;
    private final RagSearchService ragSearchService;

    public MenuGrpcService(DishRepository dishRepository,
                           PromoStockService promoStockService,
                           RagSearchService ragSearchService) {
        this.dishRepository = dishRepository;
        this.promoStockService = promoStockService;
        this.ragSearchService = ragSearchService;
    }

    @Override
    public void checkPriceAndStock(CheckRequest request, StreamObserver<CheckResponse> responseObserver) {
        responseObserver.onNext(buildCheck(request.getDishId(), request.getQuantity()));
        responseObserver.onCompleted();
    }

    @Override
    public void batchCheckPriceAndStock(BatchCheckRequest request, StreamObserver<BatchCheckResponse> responseObserver) {
        BatchCheckResponse.Builder builder = BatchCheckResponse.newBuilder();
        for (CheckRequest item : request.getItemsList()) {
            builder.addResults(buildCheck(item.getDishId(), item.getQuantity()));
        }
        responseObserver.onNext(builder.build());
        responseObserver.onCompleted();
    }

    @Override
    public void getDishDetail(GetDishRequest request, StreamObserver<DishDetail> responseObserver) {
        Dish dish = dishRepository.findById(request.getDishId()).orElse(null);
        if (dish == null) {
            responseObserver.onNext(DishDetail.newBuilder().setId(request.getDishId()).setActive(false).build());
        } else {
            responseObserver.onNext(toDetail(dish));
        }
        responseObserver.onCompleted();
    }

    @Override
    public void ragSearch(RagSearchRequest request, StreamObserver<RagSearchResponse> responseObserver) {
        List<Dish> dishes = ragSearchService.search(request.getQuery(), request.getAllergiesList(), request.getLimit());
        RagSearchResponse.Builder builder = RagSearchResponse.newBuilder();
        dishes.forEach(dish -> builder.addDishes(toDetail(dish)));
        responseObserver.onNext(builder.build());
        responseObserver.onCompleted();
    }

    private CheckResponse buildCheck(String dishId, int quantity) {
        CheckResponse.Builder builder = CheckResponse.newBuilder().setDishId(dishId);
        Dish dish = dishRepository.findById(dishId).orElse(null);
        if (dish == null) {
            return builder.setAvailable(false).setErrorMessage("Không tìm thấy món " + dishId).build();
        }
        boolean enough = dish.getStock() >= quantity;
        boolean available = dish.isActive() && enough;
        String error = null;
        if (!dish.isActive()) {
            error = "Món đang ngừng phục vụ";
        } else if (!enough) {
            error = "Chỉ còn %d phần".formatted(dish.getStock());
        }
        return builder
                .setAvailable(available)
                .setPrice(dish.getPrice())
                .setAvailableQty(dish.getStock())
                .setPromoQty((int) promoStockService.tryPeek(dishId))
                .setErrorMessage(error == null ? "" : error)
                .build();
    }

    private DishDetail toDetail(Dish dish) {
        DishDetail.Builder builder = DishDetail.newBuilder()
                .setId(dish.getId())
                .setName(dish.getName() == null ? "" : dish.getName())
                .setDescription(dish.getDescription() == null ? "" : dish.getDescription())
                .setPrice(dish.getPrice())
                .setPromoStock(dish.getPromoStock())
                .setActive(dish.isActive())
                .setCategoryId(dish.getCategoryId() == null ? "" : String.valueOf(dish.getCategoryId()));
        if (dish.getAllergens() != null && !dish.getAllergens().isBlank()) {
            builder.addAllAllergens(Arrays.stream(dish.getAllergens().split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .toList());
        }
        return builder.build();
    }
}
