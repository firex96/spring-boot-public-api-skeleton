package com.rex.api.pub.skeleton.handler

import com.rex.api.pub.skeleton.exception.CodedException
import org.slf4j.Logger

/** 업무 예외 중 클라이언트 오류(4xx `CodedException`) — 소셜 콜백처럼 응답 코드를 스스로 고르는 곳의 분류용. */
fun Throwable.isClientBusinessError(): Boolean = this is CodedException && errorCode.status in 400..499

/**
 * 처리한 예외를 로그로 남기는 공통 정책 — [clientError] 면 warn 에 코드·예외 이름·사용자에게 보인 문장만(입력값·스택 없음),
 * 아니면 error 에 스택까지. 4xx 여부는 호출자가 정한다 — 프레임워크 4xx(검증 실패 등)는 `CodedException` 이 아니어도 4xx 다.
 */
fun Logger.logHandled(clientError: Boolean, code: String, ex: Throwable, shownReason: String) {
    if (clientError) {
        warn("{} {}: {}", code, ex.javaClass.simpleName, shownReason)
    } else {
        error("{} {}", code, ex.javaClass.simpleName, ex)
    }
}