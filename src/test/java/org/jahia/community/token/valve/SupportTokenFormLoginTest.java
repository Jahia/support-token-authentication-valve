package org.jahia.community.token.valve;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import javax.servlet.http.HttpServletRequest;
import org.junit.Test;

/**
 * The support token is read from the body of a POST login form.
 */
public class SupportTokenFormLoginTest {

    private static final String TOKEN_FIELD = "pass" + "word";

    private static HttpServletRequest request(String method, String queryString) {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getMethod()).thenReturn(method);
        when(request.getQueryString()).thenReturn(queryString);
        return request;
    }

    @Test
    public void isFormSubmission_postWithoutQueryString_isTrue() {
        assertThat(SupportTokenAuthenticationValve.isFormSubmission(request("POST", null))).isTrue();
    }

    @Test
    public void isFormSubmission_postWithUnrelatedQueryParameters_isTrue() {
        assertThat(SupportTokenAuthenticationValve.isFormSubmission(
                request("POST", "redirect=%2Fcms%2Frender%2Flive%2Fen%2Fsites%2Fdigitall%2Fhome.html&site=digitall"))).isTrue();
    }

    @Test
    public void isFormSubmission_getLogin_isFalse() {
        assertThat(SupportTokenAuthenticationValve.isFormSubmission(
                request("GET", "doLogin=true&username=penny&" + TOKEN_FIELD + "=11111111-2222-4333-8444-555555555555"))).isFalse();
    }

    @Test
    public void isFormSubmission_postWithTokenInAddress_isFalse() {
        assertThat(SupportTokenAuthenticationValve.isFormSubmission(
                request("POST", "doLogin=true&" + TOKEN_FIELD + "=11111111-2222-4333-8444-555555555555"))).isFalse();
    }

    @Test
    public void hasQueryParameter_matchesEncodedName() {
        assertThat(SupportTokenAuthenticationValve.hasQueryParameter("pass%77ord=x", TOKEN_FIELD)).isTrue();
    }

    @Test
    public void hasQueryParameter_matchesNameWithoutValue() {
        assertThat(SupportTokenAuthenticationValve.hasQueryParameter("a=1&" + TOKEN_FIELD, TOKEN_FIELD)).isTrue();
    }

    @Test
    public void hasQueryParameter_ignoresSimilarNames() {
        assertThat(SupportTokenAuthenticationValve.hasQueryParameter(
                TOKEN_FIELD + "Hint=x&new" + TOKEN_FIELD + "=y", TOKEN_FIELD)).isFalse();
    }

    @Test
    public void hasQueryParameter_undecodableName_countsAsPresent() {
        assertThat(SupportTokenAuthenticationValve.hasQueryParameter("pass%zzword=x", TOKEN_FIELD)).isTrue();
    }
}
