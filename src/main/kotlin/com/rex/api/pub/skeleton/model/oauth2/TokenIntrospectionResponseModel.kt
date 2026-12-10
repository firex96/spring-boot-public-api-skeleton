package com.rex.api.pub.skeleton.model.oauth2

import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.annotation.JsonProperty

/** 토큰 검사 응답(RFC 7662 §2.2) — `POST /oauth2/introspect`. 키는 RFC 이름이고 null 키는 생략한다 — 비활성은 `{"active": false}` 만 나간다. */
@JsonInclude(JsonInclude.Include.NON_NULL)
data class TokenIntrospectionResponseModel(
    @field:JsonProperty("active")
    val active: Boolean,
    @field:JsonProperty("scope")
    val scope: String?,
    @field:JsonProperty("client_id")
    val clientId: String?,
    @field:JsonProperty("username")
    val username: String?,
    @field:JsonProperty("token_type")
    val tokenType: String?,
    @field:JsonProperty("exp")
    val exp: Long?,
    @field:JsonProperty("iat")
    val iat: Long?,
    @field:JsonProperty("nbf")
    val nbf: Long?,
    @field:JsonProperty("sub")
    val sub: String?,
    @field:JsonProperty("aud")
    val aud: String?,
    @field:JsonProperty("iss")
    val iss: String?,
    @field:JsonProperty("jti")
    val jti: String?,
)