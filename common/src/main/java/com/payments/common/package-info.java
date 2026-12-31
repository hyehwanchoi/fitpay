/**
 * 공유 커널. Money, BusinessException/ErrorCode, 이벤트 envelope 처럼 모든 컨텍스트가 쓰는 것만 둔다. 도메인 로직과 스프링 의존은 넣지
 * 않는다.
 */
package com.payments.common;
