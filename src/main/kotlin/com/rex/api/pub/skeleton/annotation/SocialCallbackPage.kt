package com.rex.api.pub.skeleton.annotation

/**
 * 이 핸들러는 소셜 로그인 결과 페이지다(`oauth2.social-callback-page-url`).
 *
 * 결과 페이지는 브라우저 체인에서 로그인 전에도 열린다(`permitAll`). `SocialCallbackPageGuard` 는 설정 경로와 겹치는 핸들러가 이 표시를
 * 갖지 않으면 기동을 막는다 — 결과 페이지가 아닌 API·보호 화면이 설정 하나로 열리지 않게. 데모를 지운 파생 프로젝트는 자기 결과 페이지
 * 핸들러에 붙인다.
 */
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class SocialCallbackPage