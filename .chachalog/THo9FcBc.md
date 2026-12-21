---
# Allowed version bumps: patch, minor, major
saml-authentication-valve: minor
---

Fixed SAML sign-in through an identity provider on another domain, such as Google, losing the page the visitor asked for. On a site served over HTTPS, the visitor now returns to that page instead of the site's post-login page.
