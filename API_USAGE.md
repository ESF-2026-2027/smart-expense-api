# API Usage — smart-expense

Ce projet a été généré comme consommateur du Kernel Yowyob.

## Configuration requise

| Variable | Rôle |
| --- | --- |
| KERNEL_BASE_URL / NEXT_PUBLIC_API_URL / EXPO_PUBLIC_API_URL | URL publique du Kernel ou du backend proxy. |
| KERNEL_CLIENT_ID / NEXT_PUBLIC_KERNEL_CLIENT_ID / EXPO_PUBLIC_KERNEL_CLIENT_ID | Identifiant ClientApplication. |
| KERNEL_API_KEY | Secret serveur uniquement. Ne jamais exposer côté navigateur ou mobile. |
| KERNEL_TENANT_ID / NEXT_PUBLIC_KERNEL_TENANT_ID / EXPO_PUBLIC_KERNEL_TENANT_ID | Tenant cible. |


## Cores du noyau consommés

| Service | Module | Préfixe du client | Droit demandé | Endpoints |
| --- | --- | --- | --- | --- |
| roles | RT-comops-roles-core | `/api/roles` | socle (aucun droit) | 10 |
| auth | RT-comops-auth-core | `/api/auth` | socle (aucun droit) | 54 |
| notification | RT-comops-notification-core | `/api/notifications` | `NOTIFICATION` | 15 |
| organization | RT-comops-organization-core | `/api/organizations` | `ORGANIZATION` | 93 |
| file | RT-comops-file-core | `/api/files` | socle (aucun droit) | 19 |

Un droit « socle » n'est pas demandé : tout backend authentifié appelle ces endpoints.
Les clients générés acceptent un chemin relatif au préfixe (`/items`) ou un chemin complet
copié depuis la liste ci-dessous (`/api/...`).

## Endpoints par core

Extraits des contrôleurs du noyau (commit `3f59d46aa3ee`).

### Roles (roles)
- `POST /api/permissions/solution`
- `GET /api/roles`
- `POST /api/roles`
- `DELETE /api/roles/{id}`
- `GET /api/roles/{id}`
- `GET /api/roles/assignments`
- `POST /api/roles/assignments`
- `DELETE /api/roles/assignments/{id}`
- `POST /api/roles/solution`
- `POST /api/roles/solution/assignments`

### Auth (auth)
- `GET /.well-known/oauth-authorization-server`
- `GET /.well-known/openid-configuration`
- `POST /api/auth/authorize`
- `POST /api/auth/captcha`
- `POST /api/auth/captcha/verify`
- `POST /api/auth/change-password`
- `POST /api/auth/discover-contexts`
- `POST /api/auth/discover-sign-up-contexts`
- `POST /api/auth/email-verification/confirm`
- `POST /api/auth/email-verification/request`
- `POST /api/auth/email-verification/resend`
- `POST /api/auth/forgot-password`
- `POST /api/auth/identify`
- `POST /api/auth/identity-migration/challenge`
- `POST /api/auth/identity-migration/confirm`
- `POST /api/auth/login`
- `POST /api/auth/login/mfa/confirm`
- `POST /api/auth/logout`
- `GET /api/auth/me/contexts`
- `GET /api/auth/me/memberships`
- `POST /api/auth/me/spaces`
- `DELETE /api/auth/me/spaces/{tenantId}`
- `POST /api/auth/me/spaces/{tenantId}/deletion-challenge`
- `GET /api/auth/me/workspaces`
- `POST /api/auth/mfa/confirm`
- `POST /api/auth/mfa/disable`
- `POST /api/auth/mfa/disable/challenge`
- `POST /api/auth/mfa/enable`
- `POST /api/auth/otp`
- `POST /api/auth/otp/verify`
- `POST /api/auth/password-reset/issue`
- `POST /api/auth/phone-verification/confirm`
- `POST /api/auth/phone-verification/request`
- `POST /api/auth/refresh`
- `POST /api/auth/register`
- `POST /api/auth/reset-password`
- `POST /api/auth/select-context`
- `POST /api/auth/sign-up`
- `POST /api/auth/switch-context`
- `POST /api/auth/users/{userId}/mfa-exemption`
- `POST /api/auth/users/{userId}/reset-password`
- `GET /api/users/me`
- `GET /api/users/me/applications`
- `PUT /api/users/me/avatar`
- `PUT /api/users/me/identity-onboarding`
- `PUT /api/users/me/onboarding`
- `PUT /api/users/me/plan`
- `GET /auth/reset-password`
- `POST /auth/reset-password`
- `GET /auth/verify-email`
- `POST /oauth2/introspect`
- `POST /oauth2/token`
- `GET /oauth2/userinfo`
- `POST /oauth2/userinfo`

### Notification (notification)
- `GET /api/notifications/deliveries`
- `POST /api/notifications/deliveries`
- `GET /api/notifications/inbox`
- `POST /api/notifications/inbox/{deliveryId}/read`
- `POST /api/notifications/platform-deliveries`
- `POST /api/notifications/preferences`
- `GET /api/notifications/preferences/me`
- `GET /api/notifications/preferences/users/{userId}`
- `GET /api/notifications/providers`
- `POST /api/notifications/providers`
- `GET /api/notifications/reminders`
- `POST /api/notifications/reminders`
- `GET /api/notifications/templates`
- `POST /api/notifications/templates`
- `POST /api/realtime/tickets`

### Organization (organization)
- `GET /api/agencies/{agencyId}/addresses`
- `POST /api/agencies/{agencyId}/addresses`
- `DELETE /api/agencies/{agencyId}/addresses/{addressId}`
- `GET /api/agencies/{agencyId}/affiliations`
- `POST /api/agencies/{agencyId}/affiliations`
- `GET /api/agencies/{agencyId}/contacts`
- `POST /api/agencies/{agencyId}/contacts`
- `DELETE /api/agencies/{agencyId}/contacts/{contactId}`
- `GET /api/agencies/{agencyId}/domains`
- `POST /api/agencies/{agencyId}/domains`
- `GET /api/agencies/{agencyId}/schedule`
- `POST /api/agencies/{agencyId}/schedule/exceptions`
- `DELETE /api/agencies/{agencyId}/schedule/exceptions/{exceptionId}`
- `PUT /api/agencies/{agencyId}/schedule/regular`
- `GET /api/agencies/{agencyId}/schedule/status`
- `GET /api/business-domains`
- `POST /api/business-domains`
- `GET /api/employees`
- `DELETE /api/employees/{membershipId}`
- `PUT /api/employees/{membershipId}`
- `POST /api/employees/{membershipId}/resend-invitation`
- `POST /api/employees/invitations/accept`
- `POST /api/employees/invite`
- `GET /api/employees/roles`
- `GET /api/organizations`
- `POST /api/organizations`
- `GET /api/organizations/{organizationId}`
- `PATCH /api/organizations/{organizationId}`
- `GET /api/organizations/{organizationId}/activities`
- `POST /api/organizations/{organizationId}/activities`
- `GET /api/organizations/{organizationId}/actors`
- `POST /api/organizations/{organizationId}/actors`
- `GET /api/organizations/{organizationId}/addresses`
- `POST /api/organizations/{organizationId}/addresses`
- `DELETE /api/organizations/{organizationId}/addresses/{addressId}`
- `GET /api/organizations/{organizationId}/agencies`
- `POST /api/organizations/{organizationId}/agencies`
- `PATCH /api/organizations/{organizationId}/agencies/{agencyId}`
- `POST /api/organizations/{organizationId}/agencies/{agencyId}/activate`
- `POST /api/organizations/{organizationId}/agencies/{agencyId}/close`
- `GET /api/organizations/{organizationId}/agencies/{agencyId}/operational-responsibilities`
- `POST /api/organizations/{organizationId}/agencies/{agencyId}/operational-responsibilities`
- `GET /api/organizations/{organizationId}/agencies/{agencyId}/operational-site-profile`
- `PUT /api/organizations/{organizationId}/agencies/{agencyId}/operational-site-profile`
- `GET /api/organizations/{organizationId}/agencies/{agencyId}/operational-site-readiness`
- `GET /api/organizations/{organizationId}/agencies/{agencyId}/physical-spaces`
- `POST /api/organizations/{organizationId}/agencies/{agencyId}/physical-spaces`
- `GET /api/organizations/{organizationId}/agencies/{agencyId}/physical-spaces/tree`
- `POST /api/organizations/{organizationId}/agencies/{agencyId}/suspend`
- `POST /api/organizations/{organizationId}/approve`
- `GET /api/organizations/{organizationId}/certifications`
- `POST /api/organizations/{organizationId}/certifications`
- `POST /api/organizations/{organizationId}/close`
- `POST /api/organizations/{organizationId}/commercial-subscriptions`
- `GET /api/organizations/{organizationId}/contacts`
- `POST /api/organizations/{organizationId}/contacts`
- `DELETE /api/organizations/{organizationId}/contacts/{contactId}`
- `GET /api/organizations/{organizationId}/delegation/change-requests`
- `POST /api/organizations/{organizationId}/delegation/change-requests`
- `POST /api/organizations/{organizationId}/delegation/change-requests/{requestId}/decision`
- `DELETE /api/organizations/{organizationId}/delegation/manager`
- `POST /api/organizations/{organizationId}/delegation/manager`
- `GET /api/organizations/{organizationId}/domains`
- `POST /api/organizations/{organizationId}/domains`
- `POST /api/organizations/{organizationId}/reject`
- `POST /api/organizations/{organizationId}/reopen`
- `GET /api/organizations/{organizationId}/services`
- `POST /api/organizations/{organizationId}/services`
- `DELETE /api/organizations/{organizationId}/services/{serviceCode}`
- `PATCH /api/organizations/{organizationId}/services/{serviceCode}/quota`
- `POST /api/organizations/{organizationId}/suspend`
- `POST /api/organizations/{organizationId}/transfer/{newOwnerId}`
- `GET /api/organizations/commercial-subscriptions/catalog`
- `POST /api/organizations/commercial-subscriptions/plans`
- `DELETE /api/organizations/commercial-subscriptions/plans/{planCode}`
- `PATCH /api/organizations/commercial-subscriptions/plans/{planCode}`
- `GET /api/organizations/my`
- `POST /api/organizations/opening-hours`
- `GET /api/organizations/opening-hours/{organizationId}/agencies/{agencyId}`
- `POST /api/organizations/points-of-interest`
- `GET /api/organizations/points-of-interest/{organizationId}/agencies/{agencyId}`
- `GET /api/organizations/search`
- `GET /api/organizations/services/catalog`
- `GET /api/organizations/services/packs`
- `GET /api/pois`
- `POST /api/pois`
- `DELETE /api/pois/link`
- `POST /api/pois/link`
- `GET /api/public/organizations/{organizationId}/branding`
- `GET /api/warehouses`
- `POST /api/warehouses`
- `DELETE /api/warehouses/{warehouseId}`
- `PATCH /api/warehouses/{warehouseId}`

### File (file)
- `POST /api/document-governance/documents/{documentLinkId}/reviews`
- `PUT /api/document-governance/organizations/{organizationId}/agencies/{agencyId}/policies/{targetType}/{documentCategory}`
- `GET /api/document-governance/organizations/{organizationId}/checklist/{targetType}/{targetId}`
- `GET /api/document-governance/organizations/{organizationId}/overview`
- `PUT /api/document-governance/organizations/{organizationId}/policies/{targetType}/{documentCategory}`
- `GET /api/document-governance/targets/{targetType}/{targetId}`
- `GET /api/document-hub/accounts/{userId}`
- `POST /api/document-hub/links`
- `GET /api/document-hub/organizations/{organizationId}`
- `GET /api/document-hub/organizations/{organizationId}/overview`
- `GET /api/document-hub/targets/{targetType}/{targetId}`
- `POST /api/files`
- `GET /api/files/{fileId}`
- `GET /api/files/{fileId}/content`
- `GET /api/files/{fileId}/metadata`
- `POST /api/files/{fileId}/reanalyze`
- `GET /api/files/{fileId}/review`
- `GET /api/files/{fileId}/signed-url`
- `GET /api/public/files/{tenantId}/{fileId}`

## Fichiers générés

- `src/main/java/com/yowyob/smartexpense/adapter/out/kernel/KernelWebClientConfiguration.java`
- `src/main/java/com/yowyob/smartexpense/adapter/out/kernel/RolesKernelClient.java`
- `src/main/java/com/yowyob/smartexpense/adapter/out/kernel/AuthKernelClient.java`
- `src/main/java/com/yowyob/smartexpense/adapter/out/kernel/NotificationKernelClient.java`
- `src/main/java/com/yowyob/smartexpense/adapter/out/kernel/OrganizationKernelClient.java`
- `src/main/java/com/yowyob/smartexpense/adapter/out/kernel/FileKernelClient.java`

## Règle importante

Les endpoints ci-dessus sont ceux du noyau au moment de la génération. Si un module change, relancer
`yowyob sync` côté initializr plutôt que de corriger cette liste à la main.
