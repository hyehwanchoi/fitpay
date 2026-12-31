/**
 * product 컨텍스트 (간소화 모듈, D-005). 계층 패키지 없이 평평하게 둔다.
 *
 * <p>엔티티(JPA 매핑 직접), XxxService(@Transactional), XxxController, XxxRepository(Spring Data)를 이 패키지에.
 * 파일이 10개를 넘으면 계층이 아니라 기능 단위로 하위 패키지를 만든다 (예: member/auth). 다른 컨텍스트, Redis, 보안 라이브러리처럼 바뀔 수 있는 바깥은
 * XxxPort 인터페이스로 감싼다.
 */
package com.payments.product;
