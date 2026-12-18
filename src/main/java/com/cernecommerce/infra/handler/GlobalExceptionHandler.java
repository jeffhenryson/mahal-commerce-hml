package com.cernecommerce.infra.handler;

import com.cernecommerce.core.domain.exception.ModuleDisabledException;
import com.cernecommerce.core.domain.exception.auth.TotpSetupRequiredException;
import com.cernecommerce.core.domain.exception.avatar.AvatarTooLargeException;
import com.cernecommerce.core.domain.exception.avatar.InvalidAvatarFormatException;
import com.cernecommerce.core.domain.exception.storage.ImageDimensionsTooLargeException;
import com.cernecommerce.core.domain.exception.storage.ImageTooLargeException;
import com.cernecommerce.core.domain.exception.storage.InvalidImageFormatException;
import com.cernecommerce.core.domain.exception.PermissionAlreadyExistsException;
import com.cernecommerce.core.domain.exception.PermissionNotFoundException;
import com.cernecommerce.core.domain.exception.RoleAlreadyExistsException;
import com.cernecommerce.core.domain.exception.auth.AccountDisabledException;
import com.cernecommerce.core.domain.exception.auth.AccountLockedException;
import com.cernecommerce.core.domain.exception.auth.DevChallengeExpiredException;
import com.cernecommerce.core.domain.exception.auth.InvalidPasswordException;
import com.cernecommerce.core.domain.exception.auth.GoogleAccountNotRegisteredException;
import com.cernecommerce.core.domain.exception.auth.OAuthTokenInvalidException;
import com.cernecommerce.core.domain.exception.auth.RegistrationDisabledException;
import com.cernecommerce.core.domain.exception.auth.InvalidRefreshTokenException;
import com.cernecommerce.core.domain.exception.auth.InvalidTotpCodeException;
import com.cernecommerce.core.domain.exception.auth.PasswordResetTokenExpiredException;
import com.cernecommerce.core.domain.exception.auth.PasswordResetTokenNotFoundException;
import com.cernecommerce.core.domain.exception.auth.RefreshTokenAlreadyUsedException;
import com.cernecommerce.core.domain.exception.auth.TotpAlreadyEnabledException;
import com.cernecommerce.core.domain.exception.auth.TotpChallengeExpiredException;
import com.cernecommerce.core.domain.exception.auth.TotpCodeRequiredException;
import com.cernecommerce.core.domain.exception.auth.TotpNotConsecutiveException;
import com.cernecommerce.core.domain.exception.auth.TotpNotEnabledException;
import com.cernecommerce.core.domain.exception.auth.RefreshTokenExpiredException;
import com.cernecommerce.core.domain.exception.auth.SessionNotFoundException;
import com.cernecommerce.core.domain.exception.ratelimit.RateLimitExceededException;
import com.cernecommerce.core.domain.exception.email.EmailAlreadyVerifiedException;
import com.cernecommerce.core.domain.exception.email.EmailDeliveryException;
import com.cernecommerce.core.domain.exception.email.InvalidEmailIntegrationException;
import com.cernecommerce.core.domain.exception.integration.InvalidIntegrationException;
import com.cernecommerce.core.domain.exception.email.EmailVerificationCodeExpiredException;
import com.cernecommerce.core.domain.exception.email.EmailVerificationCodeNotFoundException;
import com.cernecommerce.core.domain.exception.rbac.RoleNotFoundException;
import com.cernecommerce.core.domain.exception.cashback.CashbackRateAlreadyExistsException;
import com.cernecommerce.core.domain.exception.cashback.CashbackRateNotFoundException;
import com.cernecommerce.core.domain.exception.compras.SupplierNotFoundException;
import com.cernecommerce.core.domain.exception.ecommerce.CartEmptyException;
import com.cernecommerce.core.domain.exception.ecommerce.CartItemNotFoundException;
import com.cernecommerce.core.domain.exception.financeiro.CashFlowEntryNotFoundException;
import com.cernecommerce.core.domain.exception.estoque.BarcodeNotFoundException;
import com.cernecommerce.core.domain.exception.estoque.InvalidReorderCriticalQuantityException;
import com.cernecommerce.core.domain.exception.estoque.DefaultWarehouseNotConfiguredException;
import com.cernecommerce.core.domain.exception.estoque.BrandHasProductsException;
import com.cernecommerce.core.domain.exception.estoque.BrandNotFoundException;
import com.cernecommerce.core.domain.exception.estoque.CategoryHasProductsException;
import com.cernecommerce.core.domain.exception.estoque.DuplicateAttributeTypeNameException;
import com.cernecommerce.core.domain.exception.estoque.DuplicateBarcodeException;
import com.cernecommerce.core.domain.exception.estoque.DuplicateBrandNameException;
import com.cernecommerce.core.domain.exception.estoque.DuplicateKitComponentException;
import com.cernecommerce.core.domain.exception.estoque.CategoryNotFoundException;
import com.cernecommerce.core.domain.exception.estoque.DuplicateCategoryNameException;
import com.cernecommerce.core.domain.exception.estoque.ReplenishmentItemNotFoundException;
import com.cernecommerce.core.domain.exception.estoque.OpenPackageNotFoundException;
import com.cernecommerce.core.domain.exception.estoque.OpenPackageAlreadyOpenException;
import com.cernecommerce.core.domain.exception.estoque.InvalidPackagingException;
import com.cernecommerce.core.domain.exception.estoque.ParentNotSellableException;
import com.cernecommerce.core.domain.exception.estoque.PackagingNotFoundException;
import com.cernecommerce.core.domain.exception.estoque.InvalidOpenPackageUsesException;
import com.cernecommerce.core.domain.exception.estoque.NotAPackagedSessionProductException;
import com.cernecommerce.core.domain.exception.estoque.AutoReplaceInvalidLimitException;
import com.cernecommerce.core.domain.exception.estoque.ProductArchivedException;
import com.cernecommerce.core.domain.exception.estoque.MergeIntoSelfException;
import com.cernecommerce.core.domain.exception.estoque.ProductIsKitComponentException;
import com.cernecommerce.core.domain.exception.estoque.ProductNotForSaleException;
import com.cernecommerce.core.domain.exception.estoque.ProductTypeChangeInvalidException;
import com.cernecommerce.core.domain.exception.estoque.ProductHasStockHistoryException;
import com.cernecommerce.core.domain.exception.estoque.ProductIsDraftException;
import com.cernecommerce.core.domain.exception.estoque.ProductNotDraftException;
import com.cernecommerce.core.domain.exception.estoque.VariantHasStockHistoryException;
import com.cernecommerce.core.domain.exception.estoque.DuplicateSkuException;
import com.cernecommerce.core.domain.exception.estoque.DraftLimitReachedException;
import com.cernecommerce.core.domain.exception.assistente.AcaoEmExecucaoException;
import com.cernecommerce.core.domain.exception.assistente.AcaoExpiradaException;
import com.cernecommerce.core.domain.exception.assistente.AssistenteNaoConfiguradoException;
import com.cernecommerce.core.domain.exception.assistente.AssistenteOcupadoException;
import com.cernecommerce.core.domain.exception.assistente.AssistenteProvedorException;
import com.cernecommerce.core.domain.exception.assistente.ConversaNaoEncontradaException;
import com.cernecommerce.core.domain.exception.assistente.MensagemNaoEncontradaException;
import com.cernecommerce.core.domain.exception.assistente.TituloInvalidoException;
import com.cernecommerce.core.domain.exception.estoque.DuplicateWarehouseCodeException;
import com.cernecommerce.core.domain.exception.estoque.LotTrackedTransferUnsupportedException;
import com.cernecommerce.core.domain.exception.estoque.SalaoSemEstoqueException;
import com.cernecommerce.core.domain.exception.estoque.SalaoWarehouseAlreadyExistsException;
import com.cernecommerce.core.domain.exception.estoque.SameWarehouseTransferException;
import com.cernecommerce.core.domain.exception.estoque.EmptyKitRecipeException;
import com.cernecommerce.core.domain.exception.estoque.InactiveProductException;
import com.cernecommerce.core.domain.exception.estoque.InactiveWarehouseException;
import com.cernecommerce.core.domain.exception.estoque.InsufficientStockException;
import com.cernecommerce.core.domain.exception.estoque.KitComponentAlreadyInUseException;
import com.cernecommerce.core.domain.exception.estoque.KitComponentInactiveException;
import com.cernecommerce.core.domain.exception.estoque.KitComponentNotEligibleException;
import com.cernecommerce.core.domain.exception.estoque.KitComponentNotSimpleException;
import com.cernecommerce.core.domain.exception.estoque.KitInitialStockNotAllowedException;
import com.cernecommerce.core.domain.exception.estoque.KitCostNotEditableException;
import com.cernecommerce.core.domain.exception.estoque.KitDirectAdjustmentException;
import com.cernecommerce.core.domain.exception.estoque.KitTemplateNotFoundException;
import com.cernecommerce.core.domain.exception.estoque.DuplicateKitTemplateNameException;
import com.cernecommerce.core.domain.exception.estoque.DuplicatePromotionNameException;
import com.cernecommerce.core.domain.exception.estoque.InvalidPromotionPeriodException;
import com.cernecommerce.core.domain.exception.estoque.InvalidPromotionPriceException;
import com.cernecommerce.core.domain.exception.estoque.InvalidPromotionQuantityException;
import com.cernecommerce.core.domain.exception.estoque.PromotionChangedException;
import com.cernecommerce.core.domain.exception.estoque.PromotionSkuInactiveException;
import com.cernecommerce.core.domain.exception.estoque.PromotionSkuNotFoundException;
import com.cernecommerce.core.domain.exception.estoque.QuantityPromotionNotFoundException;
import com.cernecommerce.core.domain.exception.estoque.InvalidKitSelectionException;
import com.cernecommerce.core.domain.exception.pdv.CashWithdrawalExceedsDrawerException;
import com.cernecommerce.core.domain.exception.pdv.ComandaTransferNotAllowedException;
import com.cernecommerce.core.domain.exception.pedido.CashRefundRequiresOpenSessionException;
import com.cernecommerce.core.domain.exception.pedido.ExchangeItemInvalidException;
import com.cernecommerce.core.domain.exception.pedido.OrderNotExchangeableException;
import com.cernecommerce.core.domain.exception.pedido.SettlementMethodRequiredException;
import com.cernecommerce.core.domain.exception.pdv.KitItemRemovalNotAllowedException;
import com.cernecommerce.core.domain.exception.pdv.InvalidSessionTransitionException;
import com.cernecommerce.core.domain.exception.pdv.SessionNotCollectedException;
import com.cernecommerce.core.domain.exception.pdv.ComandaHasOpenItemsException;
import com.cernecommerce.core.domain.exception.pdv.InvalidPaymentChannelException;
import com.cernecommerce.core.domain.exception.pdv.SessionAddonNotFoundException;
import com.cernecommerce.core.domain.exception.pdv.CatalogItemNotAllowedOnTableException;
import com.cernecommerce.core.domain.exception.estoque.KitHasVariantsException;
import com.cernecommerce.core.domain.exception.estoque.KitSelfReferenceException;
import com.cernecommerce.core.domain.exception.estoque.LotExpiryDateMismatchException;
import com.cernecommerce.core.domain.exception.estoque.MissingLotInfoException;
import com.cernecommerce.core.domain.exception.estoque.ProductNotFoundException;
import com.cernecommerce.core.domain.exception.estoque.ProductVariantNotFoundException;
import com.cernecommerce.core.domain.exception.estoque.SkuArchivedException;
import com.cernecommerce.core.domain.exception.estoque.ReservedStockException;
import com.cernecommerce.core.domain.exception.estoque.SameSkuConversionException;
import com.cernecommerce.core.domain.exception.estoque.StockCountAlreadyOpenException;
import com.cernecommerce.core.domain.exception.estoque.StockCountNotFoundException;
import com.cernecommerce.core.domain.exception.estoque.StockCountNotOpenException;
import com.cernecommerce.core.domain.exception.estoque.StockLotNotFoundException;
import com.cernecommerce.core.domain.exception.estoque.StockReservationNotActiveException;
import com.cernecommerce.core.domain.exception.estoque.StockReservationNotFoundException;
import com.cernecommerce.core.domain.exception.estoque.UnexpectedLotInfoException;
import com.cernecommerce.core.domain.exception.estoque.UnexpectedUnitCostException;
import com.cernecommerce.core.domain.exception.estoque.WarehouseNotFoundException;
import com.cernecommerce.core.domain.exception.crm.InvalidAutomationException;
import com.cernecommerce.core.domain.exception.crm.AutomationWebhookNotConfiguredException;
import com.cernecommerce.core.domain.exception.crm.CampaignAutomationNotFoundException;
import com.cernecommerce.core.domain.exception.crm.CustomerNotFoundException;
import com.cernecommerce.core.domain.exception.crm.CustomerAlreadyExistsException;
import com.cernecommerce.core.domain.exception.crm.CustomerUnderageException;
import com.cernecommerce.core.domain.exception.pedido.InvalidDeliveryException;
import com.cernecommerce.core.domain.exception.ecommerce.AtendimentoNotFoundException;
import com.cernecommerce.core.domain.exception.ecommerce.AtendimentoTransicaoInvalidaException;
import com.cernecommerce.core.domain.exception.ecommerce.PedidoAppNaoPagoException;
import com.cernecommerce.core.domain.exception.ecommerce.PedidoAppOutroCaixaException;
import com.cernecommerce.core.domain.exception.ecommerce.OrderAlreadyAcceptedException;
import com.cernecommerce.core.domain.exception.ecommerce.OrderNotMarketplaceException;
import com.cernecommerce.core.domain.exception.ecommerce.OrderNotPendingAcceptException;
import com.cernecommerce.core.domain.exception.ecommerce.RecusaInvalidaException;
import com.cernecommerce.core.domain.exception.pedido.OrderDeliveryNotEditableException;
import com.cernecommerce.core.domain.exception.pedido.OrderHasNoDeliveryException;
import com.cernecommerce.core.domain.exception.pedido.RefundNotOwnSessionException;
import com.cernecommerce.core.domain.exception.pedido.RefundQuantityExceededException;
import com.cernecommerce.core.domain.exception.crm.DuplicateCustomerEmailException;
import com.cernecommerce.core.domain.exception.crm.DuplicateTagNameException;
import com.cernecommerce.core.domain.exception.crm.TagNotAllowedException;
import com.cernecommerce.core.domain.exception.crm.TagNotFoundException;
import com.cernecommerce.core.domain.exception.pdv.CashRegisterSessionAlreadyOpenException;
import com.cernecommerce.core.domain.exception.pdv.CashRegisterSessionClosedException;
import com.cernecommerce.core.domain.exception.pdv.CashRegisterSessionHasOpenComandasException;
import com.cernecommerce.core.domain.exception.recebivel.CreditLimitAboveCapException;
import com.cernecommerce.core.domain.exception.recebivel.CreditLimitExceededException;
import com.cernecommerce.core.domain.exception.recebivel.CustomerHasOverdueException;
import com.cernecommerce.core.domain.exception.recebivel.CustomerNotEligibleForOnAccountException;
import com.cernecommerce.core.domain.exception.recebivel.CustomerRequiredForOnAccountException;
import com.cernecommerce.core.domain.exception.recebivel.DuplicateOnAccountPaymentException;
import com.cernecommerce.core.domain.exception.recebivel.InvalidDueDateException;
import com.cernecommerce.core.domain.exception.recebivel.OnAccountNotAllowedException;
import com.cernecommerce.core.domain.exception.recebivel.OnAccountNotSupportedException;
import com.cernecommerce.core.domain.exception.recebivel.PaymentExceedsBalanceException;
import com.cernecommerce.core.domain.exception.recebivel.ReceivableNotFoundException;
import com.cernecommerce.core.domain.exception.recebivel.ReceivableNotOpenException;
import com.cernecommerce.core.domain.exception.recebivel.CashDrawerConfirmationRequiredException;
import com.cernecommerce.core.domain.exception.recebivel.ReceivablePaymentBatchAlreadyReversedException;
import com.cernecommerce.core.domain.exception.recebivel.ReceivablePaymentBatchNotFoundException;
import com.cernecommerce.core.domain.exception.pagamento.CashSessionClosedForCorrectionException;
import com.cernecommerce.core.domain.exception.pagamento.ChangeNotSupportedException;
import com.cernecommerce.core.domain.exception.pagamento.CorrectionReasonRequiredException;
import com.cernecommerce.core.domain.exception.pagamento.GatewayPaymentNotCorrectableException;
import com.cernecommerce.core.domain.exception.pagamento.InvalidCorrectionPaymentMethodException;
import com.cernecommerce.core.domain.exception.pagamento.OrderNotCorrectableException;
import com.cernecommerce.core.domain.exception.pagamento.PaymentTotalMismatchException;
import com.cernecommerce.core.domain.exception.pdv.DiscountExceedsBillException;
import com.cernecommerce.core.domain.exception.pagamento.InsufficientPaymentException;
import com.cernecommerce.core.domain.exception.pagamento.PaymentExceedsOrderTotalException;
import com.cernecommerce.core.domain.exception.pagamento.PaymentGatewayException;
import com.cernecommerce.core.domain.exception.pdv.CashRegisterSessionNotFoundException;
import com.cernecommerce.core.domain.exception.pdv.OffSystemReceiptNotFoundException;
import com.cernecommerce.core.domain.exception.pdv.CashRegisterSessionNotOwnedException;
import com.cernecommerce.core.domain.exception.pdv.LeftInDrawerExceedsCountedException;
import com.cernecommerce.core.domain.exception.compras.DuplicateSupplierTaxIdException;
import com.cernecommerce.core.domain.exception.compras.MalformedNfeXmlException;
import com.cernecommerce.core.domain.exception.compras.NfeImportAlreadyProcessedException;
import com.cernecommerce.core.domain.exception.compras.NfeImportNotFoundException;
import com.cernecommerce.core.domain.exception.compras.SupplierNotFoundByTaxIdException;
import com.cernecommerce.core.domain.exception.compras.UnmatchedNfeLineException;
import com.cernecommerce.core.domain.exception.pdv.ComandaEmptyException;
import com.cernecommerce.core.domain.exception.pdv.SaleEmptyException;
import com.cernecommerce.core.domain.exception.pdv.ComandaOnlyCourtesyException;
import com.cernecommerce.core.domain.exception.pdv.ComandaNotFoundException;
import com.cernecommerce.core.domain.exception.pdv.ComandaNotOpenException;
import com.cernecommerce.core.domain.exception.pdv.ReceiptEmailUnavailableException;
import com.cernecommerce.core.domain.exception.pdv.CourtesyNotAllowedException;
import com.cernecommerce.core.domain.exception.pdv.SessionPayLaterNotAllowedException;
import com.cernecommerce.core.domain.exception.pdv.LinkedItemRequiredException;
import com.cernecommerce.core.domain.exception.pdv.NotASessionProductException;
import com.cernecommerce.core.domain.exception.pdv.SessionHasPendingOfflineSalesException;
import com.cernecommerce.core.domain.exception.pdv.OfflinePaymentNotAllowedException;
import com.cernecommerce.core.domain.exception.pdv.OfflineSoldAtOutOfWindowException;
import com.cernecommerce.core.domain.exception.pdv.OfflineRejectionNotFoundException;
import com.cernecommerce.core.domain.exception.pdv.OfflineRejectionAlreadyResolvedException;
import com.cernecommerce.core.domain.exception.pdv.EssenceMustBeFlavorException;
import com.cernecommerce.core.domain.exception.pdv.NotAnOpenRoshException;
import com.cernecommerce.core.domain.exception.pdv.SessionTierNotFoundException;
import com.cernecommerce.core.domain.exception.pdv.SessionAssetTypeNotFoundException;
import com.cernecommerce.core.domain.exception.pdv.SessionAssetUnavailableException;
import com.cernecommerce.core.domain.exception.pdv.SessionModalityDuploException;
import com.cernecommerce.core.domain.exception.pdv.SessionEssenceNotAllowedException;
import com.cernecommerce.core.domain.exception.pdv.SessionPromoExcludedException;
import com.cernecommerce.core.domain.exception.pdv.SessionCustomerRequiredException;
import com.cernecommerce.core.domain.exception.pdv.CustomerPackageInvalidException;
import com.cernecommerce.core.domain.exception.pdv.CustomerPackageExpiredException;
import com.cernecommerce.core.domain.exception.pdv.CustomerPackageLimitException;
import com.cernecommerce.core.domain.exception.pdv.SessionPromoRequiresOpenPackageException;
import com.cernecommerce.core.domain.exception.pdv.SessionCollectedException;
import com.cernecommerce.core.domain.exception.pdv.SessionAddonNotAfterDeliveryException;
import com.cernecommerce.core.domain.exception.pdv.SessionPackagePaidException;
import com.cernecommerce.core.domain.exception.pdv.SessionLinkedLineException;
import com.cernecommerce.core.domain.exception.pdv.SessionPackagesRequiredException;
import com.cernecommerce.core.domain.exception.pdv.SessionFlavorNotInPackagesException;
import com.cernecommerce.core.domain.exception.pdv.SessionMenuConflictException;
import com.cernecommerce.core.domain.exception.pdv.NotASessionLineException;
import com.cernecommerce.core.domain.exception.pdv.NoPayLaterSessionException;
import com.cernecommerce.core.domain.exception.pdv.SessionNotAwaitingPaymentException;
import com.cernecommerce.core.domain.exception.pdv.SessionNotEditableException;
import com.cernecommerce.core.domain.exception.pdv.SessionPaidPriceChangeException;
import com.cernecommerce.core.domain.exception.pdv.LegacySessionDisabledException;
import com.cernecommerce.core.domain.exception.pdv.NotAvailableForTableException;
import com.cernecommerce.core.domain.exception.pdv.NotesTooLongException;
import com.cernecommerce.core.domain.exception.pdv.SessionEssenceRequiredException;
import com.cernecommerce.core.domain.exception.pdv.SessionEssenceSkuRequiredException;
import com.cernecommerce.core.domain.exception.pdv.SessionTierRequiredException;
import com.cernecommerce.core.domain.exception.pdv.SameFlavorMixException;
import com.cernecommerce.core.domain.exception.pdv.SessionNotPaidException;
import com.cernecommerce.core.domain.exception.pdv.SessionAlreadyDuploException;
import com.cernecommerce.core.domain.exception.pdv.SessionNotDuploException;
import com.cernecommerce.core.domain.exception.pdv.RoshAlreadyStartedException;
import com.cernecommerce.core.domain.exception.pdv.RoshAlreadyChargedException;
import com.cernecommerce.core.domain.exception.pdv.SessionNotPaidForCollectException;
import com.cernecommerce.core.domain.exception.pdv.ItemNotRoshExtraException;
import com.cernecommerce.core.domain.exception.pdv.RoshFlavorNotPendingException;
import com.cernecommerce.core.domain.exception.pdv.RoshFlavorPendingException;
import com.cernecommerce.core.domain.exception.pdv.CashSessionWarehouseMismatchException;
import com.cernecommerce.core.domain.exception.estoque.NotEnoughClosedPackagingException;
import com.cernecommerce.core.domain.exception.pdv.MenuSessionNotAllowedOnItemsException;
import com.cernecommerce.core.domain.exception.pdv.OpenRoshNotPricedException;
import com.cernecommerce.core.domain.exception.pdv.SurchargeInvalidException;
import com.cernecommerce.core.domain.exception.pdv.ComandaDiscountNotAllowedException;
import com.cernecommerce.core.domain.exception.pdv.ComandaItemNotFoundException;
import com.cernecommerce.core.domain.exception.pdv.LinkedItemIsChargedException;
import com.cernecommerce.core.domain.exception.pdv.LinkedItemMustCloseTogetherException;
import com.cernecommerce.core.domain.exception.pdv.ComandaMergeNotAllowedException;
import com.cernecommerce.core.domain.exception.pdv.ComandaPartiallyClosedException;
import com.cernecommerce.core.domain.exception.pdv.ItemNotOpenInComandaException;
import com.cernecommerce.core.domain.exception.pdv.SurchargeNotAllowedException;
import com.cernecommerce.core.domain.exception.pdv.SurchargeNotApplicableException;
import com.cernecommerce.core.domain.exception.pdv.SurchargeOnCourtesyException;
import com.cernecommerce.core.domain.exception.pdv.NoOpenCashRegisterSessionException;
import com.cernecommerce.core.domain.exception.pedido.DiscountLimitExceededException;
import com.cernecommerce.core.domain.exception.pedido.ItemDiscountExceedsGrossException;
import com.cernecommerce.core.domain.exception.pedido.InvalidOrderStatusTransitionException;
import com.cernecommerce.core.domain.exception.pedido.InvalidReportPeriodException;
import com.cernecommerce.core.domain.exception.pedido.OrderNotFoundException;
import com.cernecommerce.core.domain.exception.pedido.ProductNotPricedException;
import com.cernecommerce.core.domain.event.AuditEvent;
import com.cernecommerce.core.domain.exception.user.CustomerAccountRolesImmutableException;
import com.cernecommerce.core.domain.exception.user.CustomerAccountLinkImmutableException;
import com.cernecommerce.core.domain.exception.user.CustomerAlreadyLinkedException;
import com.cernecommerce.core.domain.exception.user.EmailAlreadyExistsException;
import com.cernecommerce.core.domain.exception.user.InviteEmailRequiredException;
import com.cernecommerce.core.domain.exception.user.UserNotFoundException;
import com.cernecommerce.core.domain.exception.user.UsernameAlreadyExistsException;
import com.cernecommerce.core.ports.out.notification.DevAlertPort;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;
import org.springframework.web.context.request.async.AsyncRequestTimeoutException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @org.springframework.beans.factory.annotation.Value("${auth.lockout.duration-minutes:15}")
    private long lockoutDurationMinutes;

    @Autowired(required = false)
    private ApplicationEventPublisher publisher;

    @Autowired(required = false)
    private DevAlertPort devAlerts;

    @ExceptionHandler(InviteEmailRequiredException.class)
    public ResponseEntity<ApiError> handleInviteEmailRequired(InviteEmailRequiredException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "INVITE_EMAIL_REQUIRED", req);
    }

    @ExceptionHandler(UserNotFoundException.class)
    public ResponseEntity<ApiError> handleUserNotFound(UserNotFoundException ex, HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "USER_NOT_FOUND", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.user.UserCustomerNotLinkedException.class)
    public ResponseEntity<ApiError> handleUserCustomerNotLinked(
            com.cernecommerce.core.domain.exception.user.UserCustomerNotLinkedException ex, HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "USER_CUSTOMER_NOT_LINKED", req);
    }

    @ExceptionHandler(RoleNotFoundException.class)
    public ResponseEntity<ApiError> handleRoleNotFound(RoleNotFoundException ex, HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "ROLE_NOT_FOUND", req);
    }

    @ExceptionHandler(PermissionNotFoundException.class)
    public ResponseEntity<ApiError> handlePermissionNotFound(PermissionNotFoundException ex, HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "PERMISSION_NOT_FOUND", req);
    }

    @ExceptionHandler(RoleAlreadyExistsException.class)
    public ResponseEntity<ApiError> handleRoleExists(RoleAlreadyExistsException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "ROLE_ALREADY_EXISTS", req);
    }

    @ExceptionHandler(PermissionAlreadyExistsException.class)
    public ResponseEntity<ApiError> handlePermissionExists(PermissionAlreadyExistsException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "PERMISSION_ALREADY_EXISTS", req);
    }

    @ExceptionHandler(DuplicateSkuException.class)
    public ResponseEntity<ApiError> handleDuplicateSku(DuplicateSkuException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "SKU_ALREADY_EXISTS", req);
    }

    @ExceptionHandler(DuplicateBarcodeException.class)
    public ResponseEntity<ApiError> handleDuplicateBarcode(DuplicateBarcodeException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "BARCODE_ALREADY_EXISTS", req);
    }

    @ExceptionHandler(BarcodeNotFoundException.class)
    public ResponseEntity<ApiError> handleBarcodeNotFound(BarcodeNotFoundException ex, HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "BARCODE_NOT_FOUND", req);
    }

    // EST-F031 / ECM-F008 / PDV-F019 — kit montável.
    @ExceptionHandler(KitTemplateNotFoundException.class)
    public ResponseEntity<ApiError> handleKitTemplateNotFound(
            KitTemplateNotFoundException ex, HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "KIT_TEMPLATE_NOT_FOUND", req);
    }

    // ─── Promoção por quantidade ("leve 4 por R$ 10") ───────────────────────────────────────

    @ExceptionHandler(QuantityPromotionNotFoundException.class)
    public ResponseEntity<ApiError> handleQuantityPromotionNotFound(QuantityPromotionNotFoundException ex,
            HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "PROMOTION_NOT_FOUND", req);
    }

    @ExceptionHandler(DuplicatePromotionNameException.class)
    public ResponseEntity<ApiError> handleDuplicatePromotionName(DuplicatePromotionNameException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "DUPLICATE_PROMOTION_NAME", req);
    }

    @ExceptionHandler(InvalidPromotionQuantityException.class)
    public ResponseEntity<ApiError> handleInvalidPromotionQuantity(InvalidPromotionQuantityException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "PROMOTION_INVALID_QUANTITY", req);
    }

    @ExceptionHandler(InvalidPromotionPriceException.class)
    public ResponseEntity<ApiError> handleInvalidPromotionPrice(InvalidPromotionPriceException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "PROMOTION_INVALID_PRICE", req);
    }

    @ExceptionHandler(InvalidPromotionPeriodException.class)
    public ResponseEntity<ApiError> handleInvalidPromotionPeriod(InvalidPromotionPeriodException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "PROMOTION_INVALID_PERIOD", req);
    }

    @ExceptionHandler(PromotionSkuNotFoundException.class)
    public ResponseEntity<ApiError> handlePromotionSkuNotFound(PromotionSkuNotFoundException ex,
            HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "PROMOTION_SKU_NOT_FOUND", req);
    }

    @ExceptionHandler(PromotionSkuInactiveException.class)
    public ResponseEntity<ApiError> handlePromotionSkuInactive(PromotionSkuInactiveException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "PROMOTION_SKU_INACTIVE", req);
    }

    /** 409 com o desconto atual no corpo: a tela recarrega as regras e mostra o novo total. */
    @ExceptionHandler(PromotionChangedException.class)
    public ResponseEntity<PromotionChangedError> handlePromotionChanged(PromotionChangedException ex,
            HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new PromotionChangedError(ex.getMessage(),
                "PROMOTION_CHANGED", Instant.now(), req.getRequestURI(), MDC.get("traceId"),
                ex.getCurrentPromotionDiscount()));
    }

    @ExceptionHandler(DuplicateKitTemplateNameException.class)
    public ResponseEntity<ApiError> handleDuplicateKitTemplateName(
            DuplicateKitTemplateNameException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "DUPLICATE_KIT_TEMPLATE_NAME", req);
    }

    // 422 e não 400: o corpo é bem-formado, é a escolha que não fecha um kit. O code diz qual
    // regra falhou, para a tela voltar ao passo certo.
    @ExceptionHandler(InvalidKitSelectionException.class)
    public ResponseEntity<ApiError> handleInvalidKitSelection(
            InvalidKitSelectionException ex, HttpServletRequest req) {
        return error(HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage(), ex.code(), req);
    }

    @ExceptionHandler(KitItemRemovalNotAllowedException.class)
    public ResponseEntity<ApiError> handleKitItemRemovalNotAllowed(
            KitItemRemovalNotAllowedException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "KIT_ITEM_REMOVAL_NOT_ALLOWED", req);
    }

    @ExceptionHandler(CategoryNotFoundException.class)
    public ResponseEntity<ApiError> handleCategoryNotFound(CategoryNotFoundException ex, HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "CATEGORY_NOT_FOUND", req);
    }

    @ExceptionHandler(DuplicateCategoryNameException.class)
    public ResponseEntity<ApiError> handleDuplicateCategoryName(DuplicateCategoryNameException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "CATEGORY_NAME_ALREADY_EXISTS", req);
    }

    @ExceptionHandler(CategoryHasProductsException.class)
    public ResponseEntity<ApiError> handleCategoryHasProducts(CategoryHasProductsException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "CATEGORY_HAS_PRODUCTS", req);
    }

    @ExceptionHandler(BrandNotFoundException.class)
    public ResponseEntity<ApiError> handleBrandNotFound(BrandNotFoundException ex, HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "BRAND_NOT_FOUND", req);
    }

    @ExceptionHandler(DuplicateBrandNameException.class)
    public ResponseEntity<ApiError> handleDuplicateBrandName(DuplicateBrandNameException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "BRAND_NAME_ALREADY_EXISTS", req);
    }

    @ExceptionHandler(BrandHasProductsException.class)
    public ResponseEntity<ApiError> handleBrandHasProducts(BrandHasProductsException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "BRAND_HAS_PRODUCTS", req);
    }

    @ExceptionHandler(DuplicateAttributeTypeNameException.class)
    public ResponseEntity<ApiError> handleDuplicateAttributeTypeName(DuplicateAttributeTypeNameException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "ATTRIBUTE_TYPE_NAME_ALREADY_EXISTS", req);
    }

    @ExceptionHandler(VariantHasStockHistoryException.class)
    public ResponseEntity<ApiError> handleVariantHasStockHistory(VariantHasStockHistoryException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "VARIANT_HAS_STOCK_HISTORY", req);
    }

    /**
     * EST-F026 — os dois recusam a exclusão de produto por motivos diferentes, e a mensagem do
     * domínio sobrevive nos dois porque ela é a instrução: uma diz para usar {@code active:false},
     * a outra diz que há histórico no caminho.
     */
    @ExceptionHandler(ProductNotDraftException.class)
    public ResponseEntity<ApiError> handleProductNotDraft(ProductNotDraftException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "PRODUCT_NOT_DRAFT", req);
    }

    @ExceptionHandler(ProductHasStockHistoryException.class)
    public ResponseEntity<ApiError> handleProductHasStockHistory(ProductHasStockHistoryException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "PRODUCT_HAS_STOCK_HISTORY", req);
    }

    /**
     * EST-F054 — exclusão lógica. {@code PRODUCT_IS_DRAFT} manda o rascunho para o DELETE;
     * {@code PRODUCT_ARCHIVED} recusa venda/entrada/kit de produto excluído; {@code SKU_ARCHIVED}
     * recusa reaproveitar o SKU dele. A mensagem é o que o front mostra no snackbar.
     */
    @ExceptionHandler(ProductIsDraftException.class)
    public ResponseEntity<ApiError> handleProductIsDraft(ProductIsDraftException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "PRODUCT_IS_DRAFT", req);
    }

    @ExceptionHandler(ProductArchivedException.class)
    public ResponseEntity<ApiError> handleProductArchived(ProductArchivedException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "PRODUCT_ARCHIVED", req);
    }

    /** EST-F055 — item de uso do salão em caminho de venda (PDV, mesa, app, troca). */
    @ExceptionHandler(ProductNotForSaleException.class)
    public ResponseEntity<ApiError> handleProductNotForSale(ProductNotForSaleException ex, HttpServletRequest req) {
        return error(HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage(), "PRODUCT_NOT_FOR_SALE", req);
    }

    /** EST-F055 — o PATCH do produto só troca o tipo entre SIMPLES e USO_SALAO. */
    @ExceptionHandler(ProductTypeChangeInvalidException.class)
    public ResponseEntity<ApiError> handleProductTypeChangeInvalid(ProductTypeChangeInvalidException ex,
            HttpServletRequest req) {
        return error(HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage(), "PRODUCT_TYPE_CHANGE_INVALID", req);
    }

    /** EST-F055 — componente de kit não vira item do salão. */
    @ExceptionHandler(ProductIsKitComponentException.class)
    public ResponseEntity<ApiError> handleProductIsKitComponent(ProductIsKitComponentException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "PRODUCT_IS_KIT_COMPONENT", req);
    }

    /** EST-F057 — mesclar categoria/marca nela mesma: CATEGORY_MERGE_SAME ou BRAND_MERGE_SAME. */
    @ExceptionHandler(MergeIntoSelfException.class)
    public ResponseEntity<ApiError> handleMergeIntoSelf(MergeIntoSelfException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), ex.code(), req);
    }

    @ExceptionHandler(SkuArchivedException.class)
    public ResponseEntity<ApiError> handleSkuArchived(SkuArchivedException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "SKU_ARCHIVED", req);
    }

    /**
     * EST-F027 — os dois são "não achei a lata", mas por motivos que levam o operador a ações
     * diferentes, e por isso não compartilham código: 404 é "abra uma, é só lançar a sessão"; 400
     * é cadastro faltando, {@code sessionsPerUnit} em branco no produto.
     */
    @ExceptionHandler(OpenPackageNotFoundException.class)
    public ResponseEntity<ApiError> handleOpenPackageNotFound(OpenPackageNotFoundException ex,
            HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "OPEN_PACKAGE_NOT_FOUND", req);
    }

    /** EST-F036 — venda ou entrada no SKU base de um produto com variações. */
    @ExceptionHandler(ParentNotSellableException.class)
    public ResponseEntity<ApiError> handleParentNotSellable(ParentNotSellableException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "PARENT_NOT_SELLABLE", req);
    }

    @ExceptionHandler(InvalidPackagingException.class)
    public ResponseEntity<ApiError> handleInvalidPackaging(InvalidPackagingException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "INVALID_PACKAGING", req);
    }

    @ExceptionHandler(PackagingNotFoundException.class)
    public ResponseEntity<ApiError> handlePackagingNotFound(PackagingNotFoundException ex, HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "PACKAGING_NOT_FOUND", req);
    }

    @ExceptionHandler(OpenPackageAlreadyOpenException.class)
    public ResponseEntity<ApiError> handleOpenPackageAlreadyOpen(OpenPackageAlreadyOpenException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "OPEN_PACKAGE_ALREADY_OPEN", req);
    }

    @ExceptionHandler(InvalidOpenPackageUsesException.class)
    public ResponseEntity<ApiError> handleInvalidOpenPackageUses(InvalidOpenPackageUsesException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "OPEN_PACKAGE_INVALID_USES", req);
    }

    @ExceptionHandler(NotAPackagedSessionProductException.class)
    public ResponseEntity<ApiError> handleNotAPackagedSessionProduct(NotAPackagedSessionProductException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "NOT_A_PACKAGED_SESSION_PRODUCT", req);
    }

    @ExceptionHandler(AutoReplaceInvalidLimitException.class)
    public ResponseEntity<ApiError> handleAutoReplaceInvalidLimit(AutoReplaceInvalidLimitException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "AUTO_REPLACE_INVALID_LIMIT", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.estoque.ProductRequestNotFoundException.class)
    public ResponseEntity<ApiError> handleProductRequestNotFound(
            com.cernecommerce.core.domain.exception.estoque.ProductRequestNotFoundException ex, HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "PRODUCT_REQUEST_NOT_FOUND", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.estoque.InvalidProductRequestTransitionException.class)
    public ResponseEntity<ApiError> handleInvalidProductRequestTransition(
            com.cernecommerce.core.domain.exception.estoque.InvalidProductRequestTransitionException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "INVALID_STATUS_TRANSITION", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.estoque.ProductRequestConflictException.class)
    public ResponseEntity<ApiError> handleProductRequestConflict(
            com.cernecommerce.core.domain.exception.estoque.ProductRequestConflictException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "PRODUCT_REQUEST_CONFLICT", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.estoque.ProductRequestCustomerRequiredException.class)
    public ResponseEntity<ApiError> handleProductRequestCustomerRequired(
            com.cernecommerce.core.domain.exception.estoque.ProductRequestCustomerRequiredException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "CUSTOMER_REQUIRED", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.estoque.SkuRequiredForArrivedException.class)
    public ResponseEntity<ApiError> handleSkuRequiredForArrived(
            com.cernecommerce.core.domain.exception.estoque.SkuRequiredForArrivedException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "SKU_REQUIRED_FOR_ARRIVED", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.estoque.ProductRequestSkuNotFoundException.class)
    public ResponseEntity<ApiError> handleProductRequestSkuNotFound(
            com.cernecommerce.core.domain.exception.estoque.ProductRequestSkuNotFoundException ex,
            HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "SKU_NOT_FOUND", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.estoque.ProductRequestValidationException.class)
    public ResponseEntity<ApiError> handleProductRequestValidation(
            com.cernecommerce.core.domain.exception.estoque.ProductRequestValidationException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "VALIDATION_ERROR", req);
    }

    @ExceptionHandler(ReplenishmentItemNotFoundException.class)
    public ResponseEntity<ApiError> handleReplenishmentItemNotFound(ReplenishmentItemNotFoundException ex,
            HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "REPLENISHMENT_ITEM_NOT_FOUND", req);
    }

    @ExceptionHandler(DuplicateWarehouseCodeException.class)
    public ResponseEntity<ApiError> handleDuplicateWarehouseCode(DuplicateWarehouseCodeException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "WAREHOUSE_CODE_ALREADY_EXISTS", req);
    }

    @ExceptionHandler(SalaoWarehouseAlreadyExistsException.class)
    public ResponseEntity<ApiError> handleSalaoWarehouseAlreadyExists(SalaoWarehouseAlreadyExistsException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "WAREHOUSE_SALAO_ALREADY_EXISTS", req);
    }

    @ExceptionHandler(SameWarehouseTransferException.class)
    public ResponseEntity<ApiError> handleSameWarehouseTransfer(SameWarehouseTransferException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "SAME_WAREHOUSE_TRANSFER", req);
    }

    @ExceptionHandler(LotTrackedTransferUnsupportedException.class)
    public ResponseEntity<ApiError> handleLotTrackedTransferUnsupported(LotTrackedTransferUnsupportedException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "LOT_TRACKED_TRANSFER_UNSUPPORTED", req);
    }

    // A mensagem é a que o PDV mostra ao atendente; o SKU fica no log, não no texto.
    @ExceptionHandler(SalaoSemEstoqueException.class)
    public ResponseEntity<ApiError> handleSalaoSemEstoque(SalaoSemEstoqueException ex, HttpServletRequest req) {
        log.info("Salão sem lata fechada de {}", ex.sku());
        return error(HttpStatus.CONFLICT, ex.getMessage(), "SALAO_SEM_ESTOQUE", req);
    }

    @ExceptionHandler(WarehouseNotFoundException.class)
    public ResponseEntity<ApiError> handleWarehouseNotFound(WarehouseNotFoundException ex, HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "WAREHOUSE_NOT_FOUND", req);
    }

    /** ECM-F002: config ausente, não erro do cliente — 503, mesma família de MODULE_DISABLED. */
    @ExceptionHandler(DefaultWarehouseNotConfiguredException.class)
    public ResponseEntity<ApiError> handleDefaultWarehouseNotConfigured(DefaultWarehouseNotConfiguredException ex,
            HttpServletRequest req) {
        return error(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage(), "DEFAULT_WAREHOUSE_NOT_CONFIGURED", req);
    }

    // ECM-F003 — carrinho do marketplace.
    @ExceptionHandler(CartEmptyException.class)
    public ResponseEntity<ApiError> handleCartEmpty(CartEmptyException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "CART_EMPTY", req);
    }

    @ExceptionHandler(CartItemNotFoundException.class)
    public ResponseEntity<ApiError> handleCartItemNotFound(CartItemNotFoundException ex, HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "CART_ITEM_NOT_FOUND", req);
    }

    @ExceptionHandler(ProductNotFoundException.class)
    public ResponseEntity<ApiError> handleProductNotFound(ProductNotFoundException ex, HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "PRODUCT_NOT_FOUND", req);
    }

    @ExceptionHandler(ProductVariantNotFoundException.class)
    public ResponseEntity<ApiError> handleProductVariantNotFound(ProductVariantNotFoundException ex,
            HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "PRODUCT_VARIANT_NOT_FOUND", req);
    }

    // EST-F015 — kits virtuais, de um nível só.
    @ExceptionHandler(EmptyKitRecipeException.class)
    public ResponseEntity<ApiError> handleEmptyKitRecipe(EmptyKitRecipeException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "KIT_RECIPE_EMPTY", req);
    }

    @ExceptionHandler(KitHasVariantsException.class)
    public ResponseEntity<ApiError> handleKitHasVariants(KitHasVariantsException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "KIT_HAS_VARIANTS", req);
    }

    @ExceptionHandler(KitComponentAlreadyInUseException.class)
    public ResponseEntity<ApiError> handleKitComponentAlreadyInUse(KitComponentAlreadyInUseException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "KIT_COMPONENT_ALREADY_IN_USE", req);
    }

    @ExceptionHandler(KitSelfReferenceException.class)
    public ResponseEntity<ApiError> handleKitSelfReference(KitSelfReferenceException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "KIT_SELF_REFERENCE", req);
    }

    @ExceptionHandler(DuplicateKitComponentException.class)
    public ResponseEntity<ApiError> handleDuplicateKitComponent(DuplicateKitComponentException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "DUPLICATE_KIT_COMPONENT", req);
    }

    @ExceptionHandler(KitComponentNotSimpleException.class)
    public ResponseEntity<ApiError> handleKitComponentNotSimple(KitComponentNotSimpleException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "KIT_COMPONENT_NOT_SIMPLE", req);
    }

    @ExceptionHandler(KitComponentNotEligibleException.class)
    public ResponseEntity<ApiError> handleKitComponentNotEligible(KitComponentNotEligibleException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "KIT_COMPONENT_NOT_ELIGIBLE", req);
    }

    @ExceptionHandler(KitComponentInactiveException.class)
    public ResponseEntity<ApiError> handleKitComponentInactive(KitComponentInactiveException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "KIT_COMPONENT_INACTIVE", req);
    }

    @ExceptionHandler(KitInitialStockNotAllowedException.class)
    public ResponseEntity<ApiError> handleKitInitialStockNotAllowed(KitInitialStockNotAllowedException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "KIT_INITIAL_STOCK_NOT_ALLOWED", req);
    }

    // ── Assistente de IA ──────────────────────────────────────────────────────

    @ExceptionHandler(ConversaNaoEncontradaException.class)
    public ResponseEntity<ApiError> handleConversaNaoEncontrada(ConversaNaoEncontradaException ex,
            HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "CONVERSA_NAO_ENCONTRADA", req);
    }

    @ExceptionHandler(MensagemNaoEncontradaException.class)
    public ResponseEntity<ApiError> handleMensagemNaoEncontrada(MensagemNaoEncontradaException ex,
            HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "MENSAGEM_NAO_ENCONTRADA", req);
    }

    @ExceptionHandler(TituloInvalidoException.class)
    public ResponseEntity<ApiError> handleTituloInvalido(TituloInvalidoException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "VALIDATION_ERROR", req);
    }

    @ExceptionHandler(AcaoExpiradaException.class)
    public ResponseEntity<ApiError> handleAcaoExpirada(AcaoExpiradaException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "ACAO_EXPIRADA", req);
    }

    @ExceptionHandler(AcaoEmExecucaoException.class)
    public ResponseEntity<ApiError> handleAcaoEmExecucao(AcaoEmExecucaoException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "ACAO_EM_EXECUCAO", req);
    }

    @ExceptionHandler(AssistenteNaoConfiguradoException.class)
    public ResponseEntity<ApiError> handleAssistenteNaoConfigurado(AssistenteNaoConfiguradoException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "ASSISTENTE_NAO_CONFIGURADO", req);
    }

    @ExceptionHandler(AssistenteOcupadoException.class)
    public ResponseEntity<ApiError> handleAssistenteOcupado(AssistenteOcupadoException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "ASSISTENTE_OCUPADO", req);
    }

    @ExceptionHandler(AssistenteProvedorException.class)
    public ResponseEntity<ApiError> handleAssistenteProvedor(AssistenteProvedorException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_GATEWAY, ex.getMessage(), "ASSISTENTE_PROVEDOR", req);
    }

    @ExceptionHandler(DraftLimitReachedException.class)
    public ResponseEntity<ApiError> handleDraftLimitReached(DraftLimitReachedException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "DRAFT_LIMIT_REACHED", req);
    }

    @ExceptionHandler(KitDirectAdjustmentException.class)
    public ResponseEntity<ApiError> handleKitDirectAdjustment(KitDirectAdjustmentException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "KIT_DIRECT_ADJUSTMENT", req);
    }


    @ExceptionHandler(KitCostNotEditableException.class)
    public ResponseEntity<ApiError> handleKitCostNotEditable(KitCostNotEditableException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "KIT_COST_NOT_EDITABLE", req);
    }

    /**
     * EST-F018: 409 e não 400 — a requisição está bem formada, o que conflita é o estado do
     * recurso. Mesma família de {@code DuplicateSkuException} e {@code STOCK_UPDATE_CONFLICT}.
     */
    @ExceptionHandler(InactiveProductException.class)
    public ResponseEntity<ApiError> handleInactiveProduct(InactiveProductException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "PRODUCT_INACTIVE", req);
    }

    @ExceptionHandler(InactiveWarehouseException.class)
    public ResponseEntity<ApiError> handleInactiveWarehouse(InactiveWarehouseException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "WAREHOUSE_INACTIVE", req);
    }

    @ExceptionHandler(StockCountAlreadyOpenException.class)
    public ResponseEntity<ApiError> handleStockCountAlreadyOpen(StockCountAlreadyOpenException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "STOCK_COUNT_ALREADY_OPEN", req);
    }

    @ExceptionHandler(StockCountNotFoundException.class)
    public ResponseEntity<ApiError> handleStockCountNotFound(StockCountNotFoundException ex, HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "STOCK_COUNT_NOT_FOUND", req);
    }

    /** Estado do balanço conflita com a operação — fechar duas vezes aplicaria o ajuste em dobro. */
    @ExceptionHandler(StockCountNotOpenException.class)
    public ResponseEntity<ApiError> handleStockCountNotOpen(StockCountNotOpenException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "STOCK_COUNT_NOT_OPEN", req);
    }

    /** PDV-F045 — abrir à mão sem embalagem fechada bastante. 409, com o código que o PDV espera. */
    @ExceptionHandler(NotEnoughClosedPackagingException.class)
    public ResponseEntity<ApiError> handleNotEnoughClosedPackaging(NotEnoughClosedPackagingException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "INSUFFICIENT_STOCK", req);
    }

    @ExceptionHandler(InsufficientStockException.class)
    public ResponseEntity<ApiError> handleInsufficientStock(InsufficientStockException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "INSUFFICIENT_STOCK", req);
    }

    // EST-C016 — irmã de InsufficientStockException, e a distinção é o ponto: "não tem" e "tem,
    // mas está reservado para um pedido online" pedem ações diferentes de quem está no balcão ou
    // na mesa — a segunda tem solução (cancelar a reserva pelo painel e vender). Sem este handler
    // a exceção caía no fallback de Exception.class e virava 500, descartando justamente a
    // mensagem que diz quanto está reservado. Contrato já especificado como 400 RESERVED_STOCK em
    // docs/plano-pdv-marketplace.md.
    @ExceptionHandler(ReservedStockException.class)
    public ResponseEntity<ApiError> handleReservedStock(ReservedStockException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "RESERVED_STOCK", req);
    }

    // EST-F025 — converter um SKU nele mesmo é saída e entrada que se anulam, deixando duas linhas
    // no ledger para um movimento que não houve. Quem quer corrigir saldo usa AJUSTE.
    @ExceptionHandler(SameSkuConversionException.class)
    public ResponseEntity<ApiError> handleSameSkuConversion(SameSkuConversionException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "SAME_SKU_CONVERSION", req);
    }

    // EST-F008 — lote e validade.
    @ExceptionHandler(MissingLotInfoException.class)
    public ResponseEntity<ApiError> handleMissingLotInfo(MissingLotInfoException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "LOT_INFO_REQUIRED", req);
    }

    @ExceptionHandler(UnexpectedLotInfoException.class)
    public ResponseEntity<ApiError> handleUnexpectedLotInfo(UnexpectedLotInfoException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "LOT_INFO_NOT_APPLICABLE", req);
    }

    // EST-F007 — custo médio ponderado.
    @ExceptionHandler(UnexpectedUnitCostException.class)
    public ResponseEntity<ApiError> handleUnexpectedUnitCost(UnexpectedUnitCostException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "UNIT_COST_NOT_APPLICABLE", req);
    }

    @ExceptionHandler(LotExpiryDateMismatchException.class)
    public ResponseEntity<ApiError> handleLotExpiryDateMismatch(LotExpiryDateMismatchException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "LOT_EXPIRY_MISMATCH", req);
    }

    @ExceptionHandler(StockLotNotFoundException.class)
    public ResponseEntity<ApiError> handleStockLotNotFound(StockLotNotFoundException ex, HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "STOCK_LOT_NOT_FOUND", req);
    }

    @ExceptionHandler(StockReservationNotFoundException.class)
    public ResponseEntity<ApiError> handleStockReservationNotFound(StockReservationNotFoundException ex,
            HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "RESERVATION_NOT_FOUND", req);
    }

    /** Reserva já resolvida (consumida, liberada ou expirada) não pode ser consumida/liberada de novo. */
    @ExceptionHandler(StockReservationNotActiveException.class)
    public ResponseEntity<ApiError> handleStockReservationNotActive(StockReservationNotActiveException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "RESERVATION_NOT_ACTIVE", req);
    }

    @ExceptionHandler(CashbackRateNotFoundException.class)
    public ResponseEntity<ApiError> handleCashbackRateNotFound(CashbackRateNotFoundException ex,
            HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "CASHBACK_RATE_NOT_FOUND", req);
    }

    /** Requisição bem formada, conflita é com a taxa já ativa na mesma abrangência — 409, não 400. */
    @ExceptionHandler(CashbackRateAlreadyExistsException.class)
    public ResponseEntity<ApiError> handleCashbackRateAlreadyExists(CashbackRateAlreadyExistsException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "CASHBACK_RATE_ALREADY_EXISTS", req);
    }

    /**
     * EST-C021 — o detalhe técnico do parser vai para o log, junto do {@code traceId} que o
     * {@link ApiError} devolve ao cliente; quem precisa investigar chega nele por ali. O corpo
     * carrega só a frase acionável, que é o que a tela exibe.
     */
    @ExceptionHandler(MalformedNfeXmlException.class)
    public ResponseEntity<ApiError> handleMalformedNfeXml(MalformedNfeXmlException ex, HttpServletRequest req) {
        if (ex.getCause() != null) {
            log.warn("XML de NF-e rejeitado em {}", req.getRequestURI(), ex.getCause());
        }
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "MALFORMED_NFE_XML", req);
    }

    /**
     * COM-F001 — sem este handler a corrida cairia no {@code DATA_INTEGRITY_VIOLATION} genérico da
     * {@code uk_supplier_tax_id} (V58), e quem cadastra um fornecedor que já existe leria "a
     * operação conflita com um registro já existente" em vez de ser levado até ele.
     */
    @ExceptionHandler(DuplicateSupplierTaxIdException.class)
    public ResponseEntity<ApiError> handleDuplicateSupplierTaxId(DuplicateSupplierTaxIdException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "SUPPLIER_TAX_ID_ALREADY_EXISTS", req);
    }

    @ExceptionHandler(SupplierNotFoundByTaxIdException.class)
    public ResponseEntity<ApiError> handleSupplierNotFoundByTaxId(SupplierNotFoundByTaxIdException ex,
            HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "SUPPLIER_NOT_FOUND_BY_TAX_ID", req);
    }

    @ExceptionHandler(NfeImportNotFoundException.class)
    public ResponseEntity<ApiError> handleNfeImportNotFound(NfeImportNotFoundException ex, HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "NFE_IMPORT_NOT_FOUND", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.compras.NfeAlreadyReceivedException.class)
    public ResponseEntity<NfeAlreadyReceivedError> handleNfeAlreadyReceived(
            com.cernecommerce.core.domain.exception.compras.NfeAlreadyReceivedException ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new NfeAlreadyReceivedError(ex.getMessage(),
                "NFE_ALREADY_RECEIVED", Instant.now(), req.getRequestURI(), MDC.get("traceId"), ex.getAccessKey(),
                ex.getGoodsReceiptId(), ex.getReceivedAt()));
    }

    @ExceptionHandler(NfeImportAlreadyProcessedException.class)
    public ResponseEntity<ApiError> handleNfeImportAlreadyProcessed(NfeImportAlreadyProcessedException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "NFE_IMPORT_ALREADY_PROCESSED", req);
    }

    @ExceptionHandler(UnmatchedNfeLineException.class)
    public ResponseEntity<ApiError> handleUnmatchedNfeLine(UnmatchedNfeLineException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "UNMATCHED_NFE_LINE", req);
    }

    @ExceptionHandler(SupplierNotFoundException.class)
    public ResponseEntity<ApiError> handleSupplierNotFound(SupplierNotFoundException ex, HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "SUPPLIER_NOT_FOUND", req);
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ApiError> handleOptimisticLock(ObjectOptimisticLockingFailureException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, "Conflito de concorrência ao atualizar o saldo de estoque, tente novamente",
                "STOCK_UPDATE_CONFLICT", req);
    }

    @ExceptionHandler(DuplicateCustomerEmailException.class)
    public ResponseEntity<ApiError> handleDuplicateCustomerEmail(DuplicateCustomerEmailException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "CUSTOMER_EMAIL_ALREADY_EXISTS", req);
    }

    @ExceptionHandler(CustomerAlreadyExistsException.class)
    public ResponseEntity<CustomerConflictError> handleCustomerAlreadyExists(CustomerAlreadyExistsException ex,
            HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new CustomerConflictError(ex.getMessage(),
                "CUSTOMER_ALREADY_EXISTS", Instant.now(), req.getRequestURI(), MDC.get("traceId"),
                ex.getMatchedBy().stream().sorted().toList(), ex.getCustomerId()));
    }

    @ExceptionHandler(RefundQuantityExceededException.class)
    public ResponseEntity<ApiError> handleRefundQuantityExceeded(RefundQuantityExceededException ex,
            HttpServletRequest req) {
        return error(HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage(), "REFUND_QUANTITY_EXCEEDED", req);
    }

    /** PED-C009 — estorno em dinheiro sem caixa aberto de quem estorna. */
    @ExceptionHandler(CashRefundRequiresOpenSessionException.class)
    public ResponseEntity<ApiError> handleCashRefundRequiresOpenSession(CashRefundRequiresOpenSessionException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "CASH_REFUND_REQUIRES_OPEN_SESSION", req);
    }

    /** PDV UX parte 4 — o pedido não aceita vincular/trocar o cliente. */
    @ExceptionHandler(com.cernecommerce.core.domain.exception.pedido.OrderNotEligibleException.class)
    public ResponseEntity<ApiError> handleOrderNotEligible(
            com.cernecommerce.core.domain.exception.pedido.OrderNotEligibleException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "ORDER_NOT_ELIGIBLE", req);
    }

    /** PDV UX parte 4 — o cliente anterior já resgatou o cashback do pedido que mudaria de dono. */
    @ExceptionHandler(com.cernecommerce.core.domain.exception.cashback.CashbackAlreadyUsedException.class)
    public ResponseEntity<ApiError> handleCashbackAlreadyUsed(
            com.cernecommerce.core.domain.exception.cashback.CashbackAlreadyUsedException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "CASHBACK_ALREADY_USED", req);
    }

    @ExceptionHandler(OrderNotExchangeableException.class)
    public ResponseEntity<ApiError> handleOrderNotExchangeable(OrderNotExchangeableException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "ORDER_NOT_EXCHANGEABLE", req);
    }

    /** V199 — nível crítico fora de {@code 0 ≤ crítico < mínimo} no ponto de reposição. */
    @ExceptionHandler(InvalidReorderCriticalQuantityException.class)
    public ResponseEntity<ApiError> handleInvalidReorderCritical(InvalidReorderCriticalQuantityException ex,
            HttpServletRequest req) {
        return error(HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage(), "REORDER_CRITICAL_INVALID", req);
    }

    @ExceptionHandler(ExchangeItemInvalidException.class)
    public ResponseEntity<ApiError> handleExchangeItemInvalid(ExchangeItemInvalidException ex, HttpServletRequest req) {
        return error(HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage(), "EXCHANGE_ITEM_INVALID", req);
    }

    @ExceptionHandler(SettlementMethodRequiredException.class)
    public ResponseEntity<ApiError> handleSettlementMethodRequired(SettlementMethodRequiredException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "SETTLEMENT_METHOD_REQUIRED", req);
    }

    @ExceptionHandler(RefundNotOwnSessionException.class)
    public ResponseEntity<ApiError> handleRefundNotOwnSession(RefundNotOwnSessionException ex, HttpServletRequest req) {
        return error(HttpStatus.FORBIDDEN, ex.getMessage(), "REFUND_NOT_OWN_SESSION", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.crm.BirthdayAlreadySetException.class)
    public ResponseEntity<ApiError> handleBirthdayAlreadySet(
            com.cernecommerce.core.domain.exception.crm.BirthdayAlreadySetException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "BIRTHDAY_ALREADY_SET", req);
    }

    @ExceptionHandler(CustomerUnderageException.class)
    public ResponseEntity<ApiError> handleCustomerUnderage(CustomerUnderageException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "CUSTOMER_UNDERAGE", req);
    }

    @ExceptionHandler(CustomerNotFoundException.class)
    public ResponseEntity<CustomerNotFoundError> handleCustomerNotFound(CustomerNotFoundException ex,
            HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new CustomerNotFoundError(ex.getMessage(),
                "CUSTOMER_NOT_FOUND", Instant.now(), req.getRequestURI(), MDC.get("traceId"), ex.mergedInto()));
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.crm.MesclaClientesException.class)
    public ResponseEntity<ApiError> handleMesclaClientes(
            com.cernecommerce.core.domain.exception.crm.MesclaClientesException ex, HttpServletRequest req) {
        HttpStatus status = switch (ex.motivo()) {
            case MERGE_INVALID_FIELD -> HttpStatus.BAD_REQUEST;
            case MERGE_SAME_CUSTOMER, MERGE_CPF_CONFLICT, MERGE_APP_ACCOUNT, MERGE_OPEN_COMANDA -> HttpStatus.CONFLICT;
        };
        return error(status, ex.getMessage(), ex.motivo().name(), req);
    }

    /** V206 — exclusão do perfil bloqueada por comanda, mesa ou sessão aberta. */
    @ExceptionHandler(com.cernecommerce.core.domain.exception.crm.CustomerHasOpenComandaException.class)
    public ResponseEntity<ApiError> handleCustomerHasOpenComanda(
            com.cernecommerce.core.domain.exception.crm.CustomerHasOpenComandaException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "CUSTOMER_HAS_OPEN_COMANDA", req);
    }

    /** V206 — exclusão do perfil bloqueada por saldo devedor em Marcados. */
    @ExceptionHandler(com.cernecommerce.core.domain.exception.crm.CustomerHasOpenBalanceException.class)
    public ResponseEntity<ApiError> handleCustomerHasOpenBalance(
            com.cernecommerce.core.domain.exception.crm.CustomerHasOpenBalanceException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "CUSTOMER_HAS_OPEN_BALANCE", req);
    }

    @ExceptionHandler(DuplicateTagNameException.class)
    public ResponseEntity<ApiError> handleDuplicateTagName(DuplicateTagNameException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "TAG_ALREADY_EXISTS", req);
    }

    @ExceptionHandler(TagNotAllowedException.class)
    public ResponseEntity<ApiError> handleTagNotAllowed(TagNotAllowedException ex, HttpServletRequest req) {
        return error(HttpStatus.FORBIDDEN, ex.getMessage(), "TAG_NOT_ALLOWED", req);
    }

    @ExceptionHandler(TagNotFoundException.class)
    public ResponseEntity<ApiError> handleTagNotFound(TagNotFoundException ex, HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "TAG_NOT_FOUND", req);
    }

    @ExceptionHandler(CampaignAutomationNotFoundException.class)
    public ResponseEntity<ApiError> handleCampaignAutomationNotFound(CampaignAutomationNotFoundException ex, HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "CAMPAIGN_AUTOMATION_NOT_FOUND", req);
    }

    @ExceptionHandler(InvalidAutomationException.class)
    public ResponseEntity<ApiError> handleInvalidAutomation(InvalidAutomationException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "INVALID_AUTOMATION", req);
    }

    @ExceptionHandler(AutomationWebhookNotConfiguredException.class)
    public ResponseEntity<ApiError> handleAutomationWebhookNotConfigured(AutomationWebhookNotConfiguredException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "AUTOMATION_WEBHOOK_NOT_CONFIGURED", req);
    }

    @ExceptionHandler(UsernameAlreadyExistsException.class)
    public ResponseEntity<ApiError> handleUsernameExists(UsernameAlreadyExistsException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "USERNAME_ALREADY_EXISTS", req);
    }

    @ExceptionHandler(EmailAlreadyExistsException.class)
    public ResponseEntity<ApiError> handleEmailExists(EmailAlreadyExistsException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "EMAIL_ALREADY_EXISTS", req);
    }

    @ExceptionHandler(EmailAlreadyVerifiedException.class)
    public ResponseEntity<ApiError> handleEmailAlreadyVerified(EmailAlreadyVerifiedException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "EMAIL_ALREADY_VERIFIED", req);
    }

    @ExceptionHandler(EmailVerificationCodeNotFoundException.class)
    public ResponseEntity<ApiError> handleVerificationCodeNotFound(EmailVerificationCodeNotFoundException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "VERIFICATION_CODE_INVALID", req);
    }

    @ExceptionHandler(EmailVerificationCodeExpiredException.class)
    public ResponseEntity<ApiError> handleVerificationCodeExpired(EmailVerificationCodeExpiredException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "VERIFICATION_CODE_EXPIRED", req);
    }

    @ExceptionHandler(AccountLockedException.class)
    public ResponseEntity<ApiError> handleAccountLocked(AccountLockedException ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header("Retry-After", String.valueOf(lockoutDurationMinutes * 60))
                .body(ApiError.of(ex.getMessage(), "ACCOUNT_LOCKED", req.getRequestURI(), MDC.get("traceId")));
    }

    @ExceptionHandler(RateLimitExceededException.class)
    public ResponseEntity<ApiError> handleRateLimitExceeded(RateLimitExceededException ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header("Retry-After", String.valueOf(ex.retryAfterSeconds()))
                .body(ApiError.of(ex.getMessage(), "RATE_LIMIT_EXCEEDED", req.getRequestURI(), MDC.get("traceId")));
    }

    @ExceptionHandler(AccountDisabledException.class)
    public ResponseEntity<ApiError> handleAccountDisabled(AccountDisabledException ex, HttpServletRequest req) {
        return error(HttpStatus.UNAUTHORIZED, "Credenciais inválidas", "INVALID_CREDENTIALS", req);
    }

    @ExceptionHandler(DisabledException.class)
    public ResponseEntity<ApiError> handleDisabled(DisabledException ex, HttpServletRequest req) {
        return error(HttpStatus.UNAUTHORIZED, "Credenciais inválidas", "INVALID_CREDENTIALS", req);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiError> handleAuth(AuthenticationException ex, HttpServletRequest req) {
        return error(HttpStatus.UNAUTHORIZED, "Credenciais inválidas", "INVALID_CREDENTIALS", req);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> handleAccessDenied(AccessDeniedException ex, HttpServletRequest req) {
        if (publisher != null) {
            publisher.publishEvent(AuditEvent.of(
                    AuditEvent.EventType.ACCESS_DENIED,
                    resolveUsername(),
                    Map.of("path", req.getRequestURI())
            ));
        }
        return error(HttpStatus.FORBIDDEN, "Acesso negado", "ACCESS_DENIED", req);
    }

    private static String resolveUsername() {
        try {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            return (auth != null && auth.isAuthenticated()) ? auth.getName() : "anonymous";
        } catch (Exception ignored) {
            return "anonymous";
        }
    }

    @ExceptionHandler(InvalidPasswordException.class)
    public ResponseEntity<ApiError> handleInvalidPassword(InvalidPasswordException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "INVALID_PASSWORD", req);
    }

    @ExceptionHandler(PasswordResetTokenNotFoundException.class)
    public ResponseEntity<ApiError> handlePasswordResetTokenNotFound(PasswordResetTokenNotFoundException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "PASSWORD_RESET_TOKEN_INVALID", req);
    }

    @ExceptionHandler(PasswordResetTokenExpiredException.class)
    public ResponseEntity<ApiError> handlePasswordResetTokenExpired(PasswordResetTokenExpiredException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "PASSWORD_RESET_TOKEN_EXPIRED", req);
    }

    @ExceptionHandler(InvalidTotpCodeException.class)
    public ResponseEntity<ApiError> handleInvalidTotpCode(InvalidTotpCodeException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "INVALID_TOTP_CODE", req);
    }

    @ExceptionHandler(TotpChallengeExpiredException.class)
    public ResponseEntity<ApiError> handleTotpChallengeExpired(TotpChallengeExpiredException ex, HttpServletRequest req) {
        return error(HttpStatus.UNAUTHORIZED, ex.getMessage(), "TOTP_CHALLENGE_EXPIRED", req);
    }

    @ExceptionHandler(TotpAlreadyEnabledException.class)
    public ResponseEntity<ApiError> handleTotpAlreadyEnabled(TotpAlreadyEnabledException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "TOTP_ALREADY_ENABLED", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.cashback.CashbackRetroactiveStaleException.class)
    public ResponseEntity<ApiError> handleCashbackRetroactiveStale(
            com.cernecommerce.core.domain.exception.cashback.CashbackRetroactiveStaleException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "CASHBACK_RETROACTIVE_STALE", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.cashback.CashbackRetroactiveNotAllowedException.class)
    public ResponseEntity<ApiError> handleCashbackRetroactiveNotAllowed(
            com.cernecommerce.core.domain.exception.cashback.CashbackRetroactiveNotAllowedException ex,
            HttpServletRequest req) {
        return error(HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage(), ex.code(), req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.notification.FailedEmailNotFoundException.class)
    public ResponseEntity<ApiError> handleFailedEmailNotFound(
            com.cernecommerce.core.domain.exception.notification.FailedEmailNotFoundException ex,
            HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "FAILED_EMAIL_NOT_FOUND", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.notification.NotificationNotFoundException.class)
    public ResponseEntity<ApiError> handleNotificationNotFound(
            com.cernecommerce.core.domain.exception.notification.NotificationNotFoundException ex,
            HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "NOTIFICATION_NOT_FOUND", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.user.SelfTargetNotAllowedException.class)
    public ResponseEntity<ApiError> handleSelfTargetNotAllowed(
            com.cernecommerce.core.domain.exception.user.SelfTargetNotAllowedException ex, HttpServletRequest req) {
        return error(HttpStatus.FORBIDDEN, ex.getMessage(), "SELF_TARGET_NOT_ALLOWED", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.user.TargetProtectedException.class)
    public ResponseEntity<ApiError> handleTargetProtected(
            com.cernecommerce.core.domain.exception.user.TargetProtectedException ex, HttpServletRequest req) {
        return error(HttpStatus.FORBIDDEN, ex.getMessage(), "TARGET_PROTECTED", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.auth.PendingLoginTokenInvalidException.class)
    public ResponseEntity<ApiError> handlePendingLoginTokenInvalid(
            com.cernecommerce.core.domain.exception.auth.PendingLoginTokenInvalidException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "PENDING_LOGIN_TOKEN_INVALID", req);
    }

    @ExceptionHandler(TotpSetupRequiredException.class)
    public ResponseEntity<ApiError> handleTotpSetupRequired(TotpSetupRequiredException ex, HttpServletRequest req) {
        return error(HttpStatus.FORBIDDEN, ex.getMessage(), "TOTP_SETUP_REQUIRED", req);
    }

    @ExceptionHandler(TotpNotEnabledException.class)
    public ResponseEntity<ApiError> handleTotpNotEnabled(TotpNotEnabledException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "TOTP_NOT_ENABLED", req);
    }

    @ExceptionHandler(ModuleDisabledException.class)
    public ResponseEntity<ApiError> handleModuleDisabled(ModuleDisabledException ex, HttpServletRequest req) {
        return error(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage(), "MODULE_DISABLED", req);
    }

    @ExceptionHandler(TotpCodeRequiredException.class)
    public ResponseEntity<ApiError> handleTotpCodeRequired(TotpCodeRequiredException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "TOTP_CODE_REQUIRED", req);
    }

    @ExceptionHandler(TotpNotConsecutiveException.class)
    public ResponseEntity<ApiError> handleTotpNotConsecutive(TotpNotConsecutiveException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "TOTP_NOT_CONSECUTIVE", req);
    }

    @ExceptionHandler(DevChallengeExpiredException.class)
    public ResponseEntity<ApiError> handleDevChallengeExpired(DevChallengeExpiredException ex, HttpServletRequest req) {
        return error(HttpStatus.GONE, ex.getMessage(), "DEV_CHALLENGE_EXPIRED", req);
    }

    @ExceptionHandler(SessionNotFoundException.class)
    public ResponseEntity<ApiError> handleSessionNotFound(SessionNotFoundException ex, HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "SESSION_NOT_FOUND", req);
    }

    @ExceptionHandler(InvalidRefreshTokenException.class)
    public ResponseEntity<ApiError> handleInvalidRefreshToken(InvalidRefreshTokenException ex, HttpServletRequest req) {
        return error(HttpStatus.UNAUTHORIZED, "Token de atualização inválido", "INVALID_REFRESH_TOKEN", req);
    }

    @ExceptionHandler(RefreshTokenExpiredException.class)
    public ResponseEntity<ApiError> handleRefreshTokenExpired(RefreshTokenExpiredException ex, HttpServletRequest req) {
        return error(HttpStatus.UNAUTHORIZED, "Sessão expirada — faça login novamente", "REFRESH_TOKEN_EXPIRED", req);
    }

    @ExceptionHandler(RefreshTokenAlreadyUsedException.class)
    public ResponseEntity<ApiError> handleRefreshTokenReuse(RefreshTokenAlreadyUsedException ex, HttpServletRequest req) {
        return error(HttpStatus.UNAUTHORIZED, "Sessão inválida — faça login novamente", "REFRESH_TOKEN_REUSED", req);
    }

    @ExceptionHandler(OAuthTokenInvalidException.class)
    public ResponseEntity<ApiError> handleOAuthTokenInvalid(OAuthTokenInvalidException ex, HttpServletRequest req) {
        return error(HttpStatus.UNAUTHORIZED, ex.getMessage(), "OAUTH_TOKEN_INVALID", req);
    }

    @ExceptionHandler(GoogleAccountNotRegisteredException.class)
    public ResponseEntity<ApiError> handleGoogleAccountNotRegistered(GoogleAccountNotRegisteredException ex,
            HttpServletRequest req) {
        return error(HttpStatus.FORBIDDEN, ex.getMessage(), "USER_NOT_FOUND", req);
    }

    @ExceptionHandler(RegistrationDisabledException.class)
    public ResponseEntity<ApiError> handleRegistrationDisabled(RegistrationDisabledException ex, HttpServletRequest req) {
        return error(HttpStatus.FORBIDDEN, ex.getMessage(), "REGISTRATION_DISABLED", req);
    }

    @ExceptionHandler(AvatarTooLargeException.class)
    public ResponseEntity<ApiError> handleAvatarTooLarge(AvatarTooLargeException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "AVATAR_TOO_LARGE", req);
    }

    @ExceptionHandler(InvalidAvatarFormatException.class)
    public ResponseEntity<ApiError> handleInvalidAvatarFormat(InvalidAvatarFormatException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "INVALID_AVATAR_FORMAT", req);
    }

    // Contrapartes de imagem de produto. Mesmos status das de avatar (400 nos dois casos): o
    // arquivo é parte do corpo da requisição, então tamanho e formato errados são erro de
    // requisição, não de estado do servidor.
    @ExceptionHandler(ImageTooLargeException.class)
    public ResponseEntity<ApiError> handleImageTooLarge(ImageTooLargeException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "IMAGE_TOO_LARGE", req);
    }

    @ExceptionHandler(ImageDimensionsTooLargeException.class)
    public ResponseEntity<ApiError> handleImageDimensionsTooLarge(ImageDimensionsTooLargeException ex,
                                                                  HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "IMAGE_DIMENSIONS_TOO_LARGE", req);
    }

    @ExceptionHandler(InvalidImageFormatException.class)
    public ResponseEntity<ApiError> handleInvalidImageFormat(InvalidImageFormatException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "INVALID_IMAGE_FORMAT", req);
    }

    @ExceptionHandler(EmailDeliveryException.class)
    public ResponseEntity<ApiError> handleEmailDelivery(EmailDeliveryException ex, HttpServletRequest req) {
        // Em /auth/register (PLAT-C053) o cadastro é desfeito: nada foi gravado e o cliente pode
        // simplesmente tentar de novo. Nos demais fluxos (reenvio, troca de email) o registro já
        // existia e o cliente deve oferecer reenviar o código.
        return error(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage(), "EMAIL_DELIVERY_FAILED", req);
    }

    @ExceptionHandler(InvalidIntegrationException.class)
    public ResponseEntity<ApiError> handleInvalidIntegration(InvalidIntegrationException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "INVALID_INTEGRATION", req);
    }

    @ExceptionHandler(InvalidEmailIntegrationException.class)
    public ResponseEntity<ApiError> handleInvalidEmailIntegration(InvalidEmailIntegrationException ex,
            HttpServletRequest req) {
        return error(HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage(), "INVALID_EMAIL_INTEGRATION", req);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiError> handleIllegalArgument(IllegalArgumentException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, "Requisição inválida", "BAD_REQUEST", req);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException ex, HttpServletRequest req) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining(", "));
        return error(HttpStatus.BAD_REQUEST, message, "VALIDATION_ERROR", req);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiError> handleConstraintViolation(ConstraintViolationException ex, HttpServletRequest req) {
        String message = ex.getConstraintViolations().stream()
                .map(cv -> cv.getPropertyPath() + ": " + cv.getMessage())
                .collect(Collectors.joining(", "));
        return error(HttpStatus.BAD_REQUEST, message, "VALIDATION_ERROR", req);
    }

    /**
     * Constraint violada em {@code @RequestParam}/{@code @PathVariable} de controller anotado com
     * {@code @Validated} (EST-C005).
     *
     * <p>Não é o mesmo caminho do {@link ConstraintViolationException} acima: desde o Spring
     * Framework 6.1 a validação de parâmetros de handler é <b>nativa</b> do
     * {@code RequestMappingHandlerAdapter}, sem proxy AOP, e lança
     * {@link HandlerMethodValidationException}. Sem este handler ela cairia no catch-all de
     * {@link Exception} e viraria 500 — que era o comportamento real de
     * {@code GET /compras/suppliers?size=200}, cujos {@code @Min}/{@code @Max} nunca tinham sido
     * exercitados por teste.</p>
     */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ApiError> handleHandlerMethodValidation(HandlerMethodValidationException ex,
            HttpServletRequest req) {
        String message = ex.getParameterValidationResults().stream()
                .flatMap(result -> result.getResolvableErrors().stream()
                        .map(err -> parameterName(result) + ": " + err.getDefaultMessage()))
                .collect(Collectors.joining(", "));
        return error(HttpStatus.BAD_REQUEST,
                message.isBlank() ? "Parâmetro de requisição inválido" : message, "VALIDATION_ERROR", req);
    }

    /** {@code getParameterName()} depende do flag {@code -parameters} do compilador. */
    private String parameterName(ParameterValidationResult result) {
        String name = result.getMethodParameter().getParameterName();
        return name == null ? "parâmetro" : name;
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadableBody(HttpMessageNotReadableException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, "Corpo da requisição inválido ou ausente", "UNREADABLE_BODY", req);
    }

    /**
     * Sem este handler, um {@code @RequestParam} obrigatório ausente cairia no catch-all de
     * {@link Exception} e devolveria 500 em vez de 400 — vale para todo endpoint com parâmetro
     * de query obrigatório, incluindo {@code GET /estoque/stock-balance} e
     * {@code GET /estoque/movements}.
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiError> handleMissingParam(MissingServletRequestParameterException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, "Parâmetro obrigatório ausente: '" + ex.getParameterName() + "'",
                "MISSING_PARAMETER", req);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> handleTypeMismatch(MethodArgumentTypeMismatchException ex, HttpServletRequest req) {
        String message = "Valor inválido para o parâmetro '" + ex.getName() + "'";
        if (ex.getRequiredType() != null && ex.getRequiredType().isEnum()) {
            String valid = Arrays.stream(ex.getRequiredType().getEnumConstants())
                    .map(Object::toString)
                    .collect(Collectors.joining(", "));
            message += ". Valores aceitos: " + valid;
        }
        return error(HttpStatus.BAD_REQUEST, message, "INVALID_ENUM_VALUE", req);
    }

    @ExceptionHandler(CashRegisterSessionNotFoundException.class)
    public ResponseEntity<ApiError> handleCashRegisterSessionNotFound(CashRegisterSessionNotFoundException ex,
            HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "CASH_REGISTER_SESSION_NOT_FOUND", req);
    }

    @ExceptionHandler(OffSystemReceiptNotFoundException.class)
    public ResponseEntity<ApiError> handleOffSystemReceiptNotFound(OffSystemReceiptNotFoundException ex,
            HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "OFF_SYSTEM_RECEIPT_NOT_FOUND", req);
    }

    // ── CRM-F010: "Marcar" ───────────────────────────────────────────────────────────────────

    @ExceptionHandler(CustomerRequiredForOnAccountException.class)
    public ResponseEntity<ApiError> handleCustomerRequiredForOnAccount(CustomerRequiredForOnAccountException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "CUSTOMER_REQUIRED_FOR_ON_ACCOUNT", req);
    }

    @ExceptionHandler(InvalidDueDateException.class)
    public ResponseEntity<ApiError> handleInvalidDueDate(InvalidDueDateException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "INVALID_DUE_DATE", req);
    }

    @ExceptionHandler(DuplicateOnAccountPaymentException.class)
    public ResponseEntity<ApiError> handleDuplicateOnAccount(DuplicateOnAccountPaymentException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "DUPLICATE_ON_ACCOUNT_PAYMENT", req);
    }

    @ExceptionHandler(OnAccountNotSupportedException.class)
    public ResponseEntity<ApiError> handleOnAccountNotSupported(OnAccountNotSupportedException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "INVALID_PAYMENT_METHOD", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.recebivel.CustomerAtencaoBlockedException.class)
    public ResponseEntity<ApiError> handleCustomerAtencaoBlocked(
            com.cernecommerce.core.domain.exception.recebivel.CustomerAtencaoBlockedException ex, HttpServletRequest req) {
        return error(HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage(), "CUSTOMER_ATENCAO_BLOCKED", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.crm.InvalidAtencaoException.class)
    public ResponseEntity<ApiError> handleInvalidAtencao(
            com.cernecommerce.core.domain.exception.crm.InvalidAtencaoException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "INVALID_ATENCAO", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.crm.AtencaoNotActiveException.class)
    public ResponseEntity<ApiError> handleAtencaoNotActive(
            com.cernecommerce.core.domain.exception.crm.AtencaoNotActiveException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "ATENCAO_NOT_ACTIVE", req);
    }

    @ExceptionHandler(CustomerNotEligibleForOnAccountException.class)
    public ResponseEntity<ApiError> handleCustomerNotEligible(CustomerNotEligibleForOnAccountException ex,
            HttpServletRequest req) {
        return error(HttpStatus.FORBIDDEN, ex.getMessage(), "CUSTOMER_NOT_ELIGIBLE", req);
    }

    @ExceptionHandler(OnAccountNotAllowedException.class)
    public ResponseEntity<ApiError> handleOnAccountNotAllowed(OnAccountNotAllowedException ex, HttpServletRequest req) {
        return error(HttpStatus.FORBIDDEN, ex.getMessage(), "ON_ACCOUNT_NOT_ALLOWED", req);
    }

    @ExceptionHandler(CreditLimitAboveCapException.class)
    public ResponseEntity<ApiError> handleCreditLimitAboveCap(CreditLimitAboveCapException ex, HttpServletRequest req) {
        return error(HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage(), "CREDIT_LIMIT_ABOVE_CAP", req);
    }

    @ExceptionHandler(CreditLimitExceededException.class)
    public ResponseEntity<CreditLimitError> handleCreditLimitExceeded(CreditLimitExceededException ex,
            HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new CreditLimitError(ex.getMessage(),
                "CREDIT_LIMIT_EXCEEDED", Instant.now(), req.getRequestURI(), MDC.get("traceId"),
                ex.getChannel() == null ? null : ex.getChannel().name(),
                ex.getLimit(), ex.getOpenBalance(), ex.getAvailable()));
    }

    @ExceptionHandler(CustomerHasOverdueException.class)
    public ResponseEntity<OverdueError> handleCustomerHasOverdue(CustomerHasOverdueException ex,
            HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new OverdueError(ex.getMessage(),
                "CUSTOMER_HAS_OVERDUE", Instant.now(), req.getRequestURI(), MDC.get("traceId"),
                ex.getOverdueBalance()));
    }

    @ExceptionHandler(ReceivableNotFoundException.class)
    public ResponseEntity<ApiError> handleReceivableNotFound(ReceivableNotFoundException ex, HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "RECEIVABLE_NOT_FOUND", req);
    }

    @ExceptionHandler(ReceivableNotOpenException.class)
    public ResponseEntity<ApiError> handleReceivableNotOpen(ReceivableNotOpenException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "RECEIVABLE_NOT_OPEN", req);
    }

    @ExceptionHandler(PaymentExceedsBalanceException.class)
    public ResponseEntity<ApiError> handlePaymentExceedsBalance(PaymentExceedsBalanceException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "PAYMENT_EXCEEDS_BALANCE", req);
    }

    @ExceptionHandler(CashDrawerConfirmationRequiredException.class)
    public ResponseEntity<ApiError> handleCashDrawerConfirmationRequired(CashDrawerConfirmationRequiredException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "CASH_CONFIRMATION_REQUIRED", req);
    }

    @ExceptionHandler(ReceivablePaymentBatchNotFoundException.class)
    public ResponseEntity<ApiError> handleReceivablePaymentBatchNotFound(ReceivablePaymentBatchNotFoundException ex,
            HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "RECEIVABLE_PAYMENT_BATCH_NOT_FOUND", req);
    }

    @ExceptionHandler(ReceivablePaymentBatchAlreadyReversedException.class)
    public ResponseEntity<ApiError> handleReceivablePaymentBatchAlreadyReversed(
            ReceivablePaymentBatchAlreadyReversedException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "RECEIVABLE_PAYMENT_ALREADY_REVERSED", req);
    }

    // ── PDV-F030: correção da forma de pagamento ────────────────────────────────────────────

    @ExceptionHandler(PaymentTotalMismatchException.class)
    public ResponseEntity<ApiError> handlePaymentTotalMismatch(PaymentTotalMismatchException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "PAYMENT_TOTAL_MISMATCH", req);
    }

    @ExceptionHandler(CorrectionReasonRequiredException.class)
    public ResponseEntity<ApiError> handleCorrectionReasonRequired(CorrectionReasonRequiredException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "REASON_REQUIRED", req);
    }

    @ExceptionHandler(InvalidCorrectionPaymentMethodException.class)
    public ResponseEntity<ApiError> handleInvalidCorrectionPaymentMethod(InvalidCorrectionPaymentMethodException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "INVALID_PAYMENT_METHOD", req);
    }

    @ExceptionHandler(CashSessionClosedForCorrectionException.class)
    public ResponseEntity<ApiError> handleCashSessionClosedForCorrection(CashSessionClosedForCorrectionException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "CASH_SESSION_CLOSED", req);
    }

    @ExceptionHandler(OrderNotCorrectableException.class)
    public ResponseEntity<ApiError> handleOrderNotCorrectable(OrderNotCorrectableException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "ORDER_NOT_CORRECTABLE", req);
    }

    @ExceptionHandler(GatewayPaymentNotCorrectableException.class)
    public ResponseEntity<ApiError> handleGatewayPaymentNotCorrectable(GatewayPaymentNotCorrectableException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "GATEWAY_PAYMENT_NOT_CORRECTABLE", req);
    }

    @ExceptionHandler(CashRegisterSessionClosedException.class)
    public ResponseEntity<ApiError> handleCashRegisterSessionClosed(CashRegisterSessionClosedException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "CASH_REGISTER_SESSION_CLOSED", req);
    }

    @ExceptionHandler(InvalidDeliveryException.class)
    public ResponseEntity<ApiError> handleInvalidDelivery(InvalidDeliveryException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "INVALID_DELIVERY", req);
    }

    // ── ECM-F010: pedidos do app no caixa ──

    @ExceptionHandler(AtendimentoNotFoundException.class)
    public ResponseEntity<ApiError> handleAtendimentoNotFound(AtendimentoNotFoundException ex, HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "PEDIDO_APP_NOT_FOUND", req);
    }

    @ExceptionHandler(AtendimentoTransicaoInvalidaException.class)
    public ResponseEntity<ApiError> handleAtendimentoTransicao(AtendimentoTransicaoInvalidaException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "PEDIDO_APP_TRANSICAO_INVALIDA", req);
    }

    @ExceptionHandler(PedidoAppOutroCaixaException.class)
    public ResponseEntity<ApiError> handlePedidoAppOutroCaixa(PedidoAppOutroCaixaException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "PEDIDO_APP_OUTRO_CAIXA", req);
    }

    @ExceptionHandler(PedidoAppNaoPagoException.class)
    public ResponseEntity<ApiError> handlePedidoAppNaoPago(PedidoAppNaoPagoException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "PEDIDO_APP_NAO_PAGO", req);
    }

    // ── ECM-F012: aceite e recusa pela Central de Pedidos ──

    @ExceptionHandler(OrderNotMarketplaceException.class)
    public ResponseEntity<ApiError> handleOrderNotMarketplace(OrderNotMarketplaceException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "ORDER_NOT_MARKETPLACE", req);
    }

    @ExceptionHandler(OrderNotPendingAcceptException.class)
    public ResponseEntity<ApiError> handleOrderNotPendingAccept(OrderNotPendingAcceptException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "ORDER_NOT_PENDING_ACCEPT", req);
    }

    @ExceptionHandler(OrderAlreadyAcceptedException.class)
    public ResponseEntity<ApiError> handleOrderAlreadyAccepted(OrderAlreadyAcceptedException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "ORDER_ALREADY_ACCEPTED", req);
    }

    @ExceptionHandler(RecusaInvalidaException.class)
    public ResponseEntity<ApiError> handleRecusaInvalida(RecusaInvalidaException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "INVALID_REJECTION", req);
    }

    // ── ECM-F013: configuração do recebimento e fluxo do card da Central de Pedidos ──

    @ExceptionHandler(com.cernecommerce.core.domain.exception.ecommerce.CentralPedidosConfigInvalidaException.class)
    public ResponseEntity<ApiError> handleCentralPedidosConfigInvalida(
            com.cernecommerce.core.domain.exception.ecommerce.CentralPedidosConfigInvalidaException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "INVALID_CENTRAL_CONFIG", req);
    }

    /** LOJA_FECHADA, MODALIDADE_INDISPONIVEL, PEDIDO_MINIMO ou FORA_DA_AREA — o código vem da exceção. */
    @ExceptionHandler(com.cernecommerce.core.domain.exception.ecommerce.PedidoAppIndisponivelException.class)
    public ResponseEntity<ApiError> handlePedidoAppIndisponivel(
            com.cernecommerce.core.domain.exception.ecommerce.PedidoAppIndisponivelException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), ex.codigo(), req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.pedido.InvalidTrackingUrlException.class)
    public ResponseEntity<ApiError> handleInvalidTrackingUrl(
            com.cernecommerce.core.domain.exception.pedido.InvalidTrackingUrlException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "INVALID_TRACKING_URL", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.salao.QrPausadoException.class)
    public ResponseEntity<ApiError> handleQrPausado(com.cernecommerce.core.domain.exception.salao.QrPausadoException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "QR_PAUSADO", req);
    }

    @ExceptionHandler(OrderHasNoDeliveryException.class)
    public ResponseEntity<ApiError> handleOrderHasNoDelivery(OrderHasNoDeliveryException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "ORDER_HAS_NO_DELIVERY", req);
    }

    @ExceptionHandler(OrderDeliveryNotEditableException.class)
    public ResponseEntity<ApiError> handleOrderDeliveryNotEditable(OrderDeliveryNotEditableException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "ORDER_DELIVERY_NOT_EDITABLE", req);
    }

    @ExceptionHandler(CashRegisterSessionAlreadyOpenException.class)
    public ResponseEntity<ApiError> handleSessionAlreadyOpen(CashRegisterSessionAlreadyOpenException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "SESSION_ALREADY_OPEN", req);
    }

    @ExceptionHandler(NoOpenCashRegisterSessionException.class)
    public ResponseEntity<ApiError> handleNoOpenSession(NoOpenCashRegisterSessionException ex,
            HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "NO_OPEN_SESSION", req);
    }

    /**
     * PDV-C004: 403 e não 404. A sessão existe e o chamador sabe disso — o que falta é ela ser dele.
     * Um 404 aqui esconderia a causa real e faria o operador procurar um caixa que está lá.
     */
    @ExceptionHandler(CashRegisterSessionNotOwnedException.class)
    public ResponseEntity<ApiError> handleSessionNotOwned(CashRegisterSessionNotOwnedException ex,
            HttpServletRequest req) {
        return error(HttpStatus.FORBIDDEN, ex.getMessage(), "SESSION_NOT_OWNED", req);
    }

    @ExceptionHandler(LeftInDrawerExceedsCountedException.class)
    public ResponseEntity<ApiError> handleLeftInDrawerExceedsCounted(LeftInDrawerExceedsCountedException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "LEFT_IN_DRAWER_EXCEEDS_COUNTED", req);
    }

    @ExceptionHandler(OrderNotFoundException.class)
    public ResponseEntity<ApiError> handleOrderNotFound(OrderNotFoundException ex, HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "ORDER_NOT_FOUND", req);
    }

    @ExceptionHandler(ComandaNotFoundException.class)
    public ResponseEntity<ApiError> handleComandaNotFound(ComandaNotFoundException ex, HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "COMANDA_NOT_FOUND", req);
    }

    /** PDV-F009: mesma família de CASH_REGISTER_SESSION_CLOSED — o request está bem formado, o estado da comanda que não permite. */
    @ExceptionHandler(ReceiptEmailUnavailableException.class)
    public ResponseEntity<ApiError> handleReceiptEmailUnavailable(ReceiptEmailUnavailableException ex,
            HttpServletRequest req) {
        return error(HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage(), "RECEIPT_EMAIL_UNAVAILABLE", req);
    }

    @ExceptionHandler(ComandaNotOpenException.class)
    public ResponseEntity<ApiError> handleComandaNotOpen(ComandaNotOpenException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "COMANDA_NOT_OPEN", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.cashback.CashbackEntryNotFoundException.class)
    public ResponseEntity<ApiError> handleCashbackEntryNotFound(
            com.cernecommerce.core.domain.exception.cashback.CashbackEntryNotFoundException ex, HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "CASHBACK_ENTRY_NOT_FOUND", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.cashback.CashbackEntryNotRevocableException.class)
    public ResponseEntity<ApiError> handleCashbackEntryNotRevocable(
            com.cernecommerce.core.domain.exception.cashback.CashbackEntryNotRevocableException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "CASHBACK_ENTRY_NOT_REVOCABLE", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.crm.InvalidNoteAttachmentException.class)
    public ResponseEntity<ApiError> handleInvalidNoteAttachment(
            com.cernecommerce.core.domain.exception.crm.InvalidNoteAttachmentException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "INVALID_NOTE_ATTACHMENT", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.crm.CustomerNoteAttachmentNotFoundException.class)
    public ResponseEntity<ApiError> handleNoteAttachmentNotFound(
            com.cernecommerce.core.domain.exception.crm.CustomerNoteAttachmentNotFoundException ex,
            HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "NOTE_ATTACHMENT_NOT_FOUND", req);
    }

    /** Upload acima de spring.servlet.multipart.max-request-size (6 MB): 413 legível, e não 500. */
    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiError> handleMaxUploadSize(org.springframework.web.multipart.MaxUploadSizeExceededException ex,
            HttpServletRequest req) {
        return error(HttpStatus.PAYLOAD_TOO_LARGE, "Arquivo(s) acima do limite de 6 MB por envio", "PAYLOAD_TOO_LARGE",
                req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.pedido.InvalidSalesGoalAmountException.class)
    public ResponseEntity<ApiError> handleInvalidSalesGoalAmount(
            com.cernecommerce.core.domain.exception.pedido.InvalidSalesGoalAmountException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "INVALID_AMOUNT", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.pedido.InvalidSalesGoalStretchException.class)
    public ResponseEntity<ApiError> handleInvalidSalesGoalStretch(
            com.cernecommerce.core.domain.exception.pedido.InvalidSalesGoalStretchException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "INVALID_STRETCH_AMOUNT", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.pedido.ClosedMonthGoalException.class)
    public ResponseEntity<ApiError> handleClosedMonthGoal(
            com.cernecommerce.core.domain.exception.pedido.ClosedMonthGoalException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "CLOSED_MONTH_GOAL", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.pedido.SalesGoalNotFoundException.class)
    public ResponseEntity<ApiError> handleSalesGoalNotFound(
            com.cernecommerce.core.domain.exception.pedido.SalesGoalNotFoundException ex, HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "SALES_GOAL_NOT_FOUND", req);
    }

    /** Produtos em teste (V222): campo da decisão, do PATCH ou da configuração ausente ou inválido. */
    @ExceptionHandler(com.cernecommerce.core.domain.exception.estoque.InvalidProdutoTesteException.class)
    public ResponseEntity<ApiError> handleInvalidProdutoTeste(
            com.cernecommerce.core.domain.exception.estoque.InvalidProdutoTesteException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "INVALID_PRODUTO_TESTE", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.estoque.ProdutoTesteNotFoundException.class)
    public ResponseEntity<ApiError> handleProdutoTesteNotFound(
            com.cernecommerce.core.domain.exception.estoque.ProdutoTesteNotFoundException ex, HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "PRODUTO_TESTE_NOT_FOUND", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.estoque.ProdutoTesteJaDecididoException.class)
    public ResponseEntity<ApiError> handleProdutoTesteJaDecidido(
            com.cernecommerce.core.domain.exception.estoque.ProdutoTesteJaDecididoException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "PRODUTO_TESTE_DECIDIDO", req);
    }

    // ── Contagem cega (V225–V227, PROMPT_BACKEND_CAIXAS_CONTAGEM §2) ──────────────────────────

    @ExceptionHandler(com.cernecommerce.core.domain.exception.estoque.StockCountScopeOverlapException.class)
    public ResponseEntity<StockCountScopeOverlapError> handleStockCountScopeOverlap(
            com.cernecommerce.core.domain.exception.estoque.StockCountScopeOverlapException ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new StockCountScopeOverlapError(ex.getMessage(),
                "STOCK_COUNT_SCOPE_OVERLAP", Instant.now(), req.getRequestURI(), MDC.get("traceId"),
                ex.getCountId(), ex.getDisplayNumber()));
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.estoque.CategoryTakenException.class)
    public ResponseEntity<CategoryTakenError> handleCategoryTaken(
            com.cernecommerce.core.domain.exception.estoque.CategoryTakenException ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new CategoryTakenError(ex.getMessage(),
                "CATEGORY_TAKEN", Instant.now(), req.getRequestURI(), MDC.get("traceId"), ex.getCategories()));
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.estoque.CountItemNotInScopeException.class)
    public ResponseEntity<ApiError> handleCountItemNotInScope(
            com.cernecommerce.core.domain.exception.estoque.CountItemNotInScopeException ex, HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "NOT_IN_SCOPE", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.estoque.InvalidCountItemException.class)
    public ResponseEntity<ApiError> handleInvalidCountItem(
            com.cernecommerce.core.domain.exception.estoque.InvalidCountItemException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "INVALID_COUNT_ITEM", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.estoque.EmptyCountScopeException.class)
    public ResponseEntity<ApiError> handleEmptyCountScope(
            com.cernecommerce.core.domain.exception.estoque.EmptyCountScopeException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "STOCK_COUNT_EMPTY_SCOPE", req);
    }

    /** {@code USE_APPROVE} no /close, {@code USE_PUT} no POST /items, {@code USE_BLIND_CANCEL} no cancelamento interno. */
    @ExceptionHandler(com.cernecommerce.core.domain.exception.estoque.BlindStockCountException.class)
    public ResponseEntity<ApiError> handleBlindStockCount(
            com.cernecommerce.core.domain.exception.estoque.BlindStockCountException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), ex.code(), req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.estoque.InvalidCountDecisionException.class)
    public ResponseEntity<ApiError> handleInvalidCountDecision(
            com.cernecommerce.core.domain.exception.estoque.InvalidCountDecisionException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "INVALID_COUNT_DECISION", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.estoque.CountItemAlreadyApprovedException.class)
    public ResponseEntity<ApiError> handleCountItemAlreadyApproved(
            com.cernecommerce.core.domain.exception.estoque.CountItemAlreadyApprovedException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "COUNT_ITEM_ALREADY_APPROVED", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.estoque.StockCountCancelForbiddenException.class)
    public ResponseEntity<ApiError> handleStockCountCancelForbidden(
            com.cernecommerce.core.domain.exception.estoque.StockCountCancelForbiddenException ex, HttpServletRequest req) {
        return error(HttpStatus.FORBIDDEN, ex.getMessage(), "STOCK_COUNT_CANCEL_FORBIDDEN", req);
    }

    // ── Caixas (V223/V224, PROMPT_BACKEND_CAIXAS_CONTAGEM §1) ──────────────────────────────────

    @ExceptionHandler(com.cernecommerce.core.domain.exception.estoque.BoxControlNotAllowedException.class)
    public ResponseEntity<BoxControlNotAllowedError> handleBoxControlNotAllowed(
            com.cernecommerce.core.domain.exception.estoque.BoxControlNotAllowedException ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(new BoxControlNotAllowedError(
                ex.getMessage(), "BOX_CONTROL_NOT_ALLOWED", Instant.now(), req.getRequestURI(), MDC.get("traceId"),
                ex.getReason()));
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.estoque.BoxControlDisabledException.class)
    public ResponseEntity<ApiError> handleBoxControlDisabled(
            com.cernecommerce.core.domain.exception.estoque.BoxControlDisabledException ex, HttpServletRequest req) {
        return error(HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage(), "BOX_CONTROL_DISABLED", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.estoque.BoxControlledAbsoluteAdjustException.class)
    public ResponseEntity<ApiError> handleBoxControlledAbsoluteAdjust(
            com.cernecommerce.core.domain.exception.estoque.BoxControlledAbsoluteAdjustException ex, HttpServletRequest req) {
        return error(HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage(), "BOX_CONTROLLED_ABSOLUTE_ADJUST", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.estoque.BoxCompositionMismatchException.class)
    public ResponseEntity<ApiError> handleBoxCompositionMismatch(
            com.cernecommerce.core.domain.exception.estoque.BoxCompositionMismatchException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "BOX_COMPOSITION_MISMATCH", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.estoque.BoxNotClosedException.class)
    public ResponseEntity<ApiError> handleBoxNotClosed(
            com.cernecommerce.core.domain.exception.estoque.BoxNotClosedException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "BOX_NOT_CLOSED", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.estoque.NoClosedBoxException.class)
    public ResponseEntity<ApiError> handleNoClosedBox(
            com.cernecommerce.core.domain.exception.estoque.NoClosedBoxException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "NO_CLOSED_BOX", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.estoque.StockBoxNotFoundException.class)
    public ResponseEntity<ApiError> handleStockBoxNotFound(
            com.cernecommerce.core.domain.exception.estoque.StockBoxNotFoundException ex, HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "STOCK_BOX_NOT_FOUND", req);
    }

    /** Lista de clientes: filtro que não dá para entender (PROMPT_BACKEND_CRM_FICHAS §0). */
    @ExceptionHandler(com.cernecommerce.core.domain.exception.crm.InvalidCustomerFilterException.class)
    public ResponseEntity<ApiError> handleInvalidCustomerFilter(
            com.cernecommerce.core.domain.exception.crm.InvalidCustomerFilterException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "INVALID_FILTER", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.crm.ConfigOportunidadesInvalidaException.class)
    public ResponseEntity<ApiError> handleConfigOportunidades(
            com.cernecommerce.core.domain.exception.crm.ConfigOportunidadesInvalidaException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "VALIDATION_ERROR", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.crm.ContatoException.class)
    public ResponseEntity<ApiError> handleContato(com.cernecommerce.core.domain.exception.crm.ContatoException ex,
            HttpServletRequest req) {
        HttpStatus status = ex.motivo() == com.cernecommerce.core.domain.exception.crm.ContatoException.Motivo
                .CONTACT_NOT_FOUND ? HttpStatus.NOT_FOUND : HttpStatus.CONFLICT;
        return error(status, ex.getMessage(), ex.motivo().name(), req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.crm.SegmentoSalvoException.class)
    public ResponseEntity<ApiError> handleSegmentoSalvo(
            com.cernecommerce.core.domain.exception.crm.SegmentoSalvoException ex, HttpServletRequest req) {
        HttpStatus status = switch (ex.motivo()) {
            case SEGMENT_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case SEGMENT_NAME_TAKEN, SEGMENT_IN_USE -> HttpStatus.CONFLICT;
        };
        return error(status, ex.getMessage(), ex.motivo().name(), req);
    }

    /** Lista do catálogo no servidor: filtro que não dá para entender (PROMPT_BACKEND_CATALOGO_LISTA §1.3). */
    @ExceptionHandler(com.cernecommerce.core.domain.exception.estoque.InvalidCatalogFilterException.class)
    public ResponseEntity<ApiError> handleInvalidCatalogFilter(
            com.cernecommerce.core.domain.exception.estoque.InvalidCatalogFilterException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "INVALID_FILTER", req);
    }

    /** Apelido de produto fora das regras (PROMPT_BACKEND_BUSCA_PRODUTOS §4); a mensagem diz qual. */
    @ExceptionHandler(com.cernecommerce.core.domain.exception.estoque.AliasInvalidoException.class)
    public ResponseEntity<ApiError> handleAliasInvalido(
            com.cernecommerce.core.domain.exception.estoque.AliasInvalidoException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "ALIAS_INVALIDO", req);
    }

    /** Sinônimos de busca (PROMPT_BACKEND_BUSCA_PRODUTOS §5). */
    @ExceptionHandler(com.cernecommerce.core.domain.exception.estoque.SinonimoInvalidoException.class)
    public ResponseEntity<ApiError> handleSinonimoInvalido(
            com.cernecommerce.core.domain.exception.estoque.SinonimoInvalidoException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "SINONIMO_INVALIDO", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.estoque.SinonimoDuplicadoException.class)
    public ResponseEntity<ApiError> handleSinonimoDuplicado(
            com.cernecommerce.core.domain.exception.estoque.SinonimoDuplicadoException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "SINONIMO_DUPLICADO", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.estoque.SinonimoNaoEncontradoException.class)
    public ResponseEntity<ApiError> handleSinonimoNaoEncontrado(
            com.cernecommerce.core.domain.exception.estoque.SinonimoNaoEncontradoException ex,
            HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "SINONIMO_NAO_ENCONTRADO", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.ecommerce.CentralPedidosQueryException.class)
    public ResponseEntity<ApiError> handleCentralPedidosQuery(
            com.cernecommerce.core.domain.exception.ecommerce.CentralPedidosQueryException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), ex.code(), req);
    }

    @ExceptionHandler(SaleEmptyException.class)
    public ResponseEntity<ApiError> handleSaleEmpty(SaleEmptyException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "SALE_EMPTY", req);
    }

    @ExceptionHandler(ComandaEmptyException.class)
    public ResponseEntity<ApiError> handleComandaEmpty(ComandaEmptyException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "COMANDA_EMPTY", req);
    }

    /**
     * PDV-F010 — comanda cujo total é zero por ser toda de cortesia. Irmã de
     * {@code COMANDA_EMPTY}: as duas fecham a porta do pedido concluído de R$ 0.
     */
    @ExceptionHandler(ComandaOnlyCourtesyException.class)
    public ResponseEntity<ApiError> handleComandaOnlyCourtesy(ComandaOnlyCourtesyException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "COMANDA_ONLY_COURTESY", req);
    }

    /**
     * PDV-F010 — modo de sessão pedido para um SKU que não é produto de sessão. 400: o que está
     * errado é a combinação no corpo, não o estado do cadastro.
     */
    @ExceptionHandler(NotASessionProductException.class)
    public ResponseEntity<ApiError> handleNotASessionProduct(NotASessionProductException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "NOT_A_SESSION_PRODUCT", req);
    }

    /** PDV-F042 — a essência da sessão é o sabor (a variação), não o produto base com variações. */
    @ExceptionHandler(EssenceMustBeFlavorException.class)
    public ResponseEntity<ApiError> handleEssenceMustBeFlavor(EssenceMustBeFlavorException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "ESSENCE_MUST_BE_FLAVOR", req);
    }

    /** PDV-F010 — open rosh num produto sem preço de consumo livre. Sem fallback: recusa. */
    @ExceptionHandler(OpenRoshNotPricedException.class)
    public ResponseEntity<ApiError> handleOpenRoshNotPriced(OpenRoshNotPricedException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "OPEN_ROSH_NOT_PRICED", req);
    }

    /**
     * PDV-F010 — cortesia sem {@code PDV_COMANDA_COURTESY}. 403 pela mesma razão de
     * {@code PDV_SALE_DISCOUNT}: linha a preço zero é desconto de 100%.
     */
    @ExceptionHandler(CourtesyNotAllowedException.class)
    public ResponseEntity<ApiError> handleCourtesyNotAllowed(CourtesyNotAllowedException ex,
            HttpServletRequest req) {
        return error(HttpStatus.FORBIDDEN, ex.getMessage(), "COURTESY_NOT_ALLOWED", req);
    }

    /** PDV-F034 — sessão paga no final sem {@code PDV_SESSION_PAY_LATER}. */
    @ExceptionHandler(SessionPayLaterNotAllowedException.class)
    public ResponseEntity<ApiError> handleSessionPayLaterNotAllowed(SessionPayLaterNotAllowedException ex,
            HttpServletRequest req) {
        return error(HttpStatus.FORBIDDEN, ex.getMessage(), "SESSION_PAY_LATER_NOT_ALLOWED", req);
    }

    /** PDV-F010 — segundo sabor ou troca sem linha de origem válida na mesma comanda. */
    @ExceptionHandler(LinkedItemRequiredException.class)
    public ResponseEntity<ApiError> handleLinkedItemRequired(LinkedItemRequiredException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "LINKED_ITEM_REQUIRED", req);
    }

    /**
     * PDV-F010 — troca apontando para linha que não é open rosh. 409 e não 400: o id existe e é
     * válido; o que impede é o estado daquela linha.
     */
    // ── Autoatendimento do Salão (QR da mesa) ──────────────────────────────────────────────
    // A mensagem vai como está para a página do lead e para o PDV: é ela que diz o que fazer.

    @ExceptionHandler(com.cernecommerce.core.domain.exception.salao.SalaoMesaNotFoundException.class)
    public ResponseEntity<ApiError> handleSalaoMesaNotFound(
            com.cernecommerce.core.domain.exception.salao.SalaoMesaNotFoundException ex, HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "SALAO_MESA_NOT_FOUND", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.salao.SalaoMesaNomeDuplicadoException.class)
    public ResponseEntity<ApiError> handleSalaoMesaNomeDuplicado(
            com.cernecommerce.core.domain.exception.salao.SalaoMesaNomeDuplicadoException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "SALAO_MESA_NOME_DUPLICADO", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.salao.SolicitacaoNotFoundException.class)
    public ResponseEntity<ApiError> handleSolicitacaoNotFound(
            com.cernecommerce.core.domain.exception.salao.SolicitacaoNotFoundException ex, HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "SOLICITACAO_NOT_FOUND", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.salao.SolicitacaoJaPendenteException.class)
    public ResponseEntity<ApiError> handleSolicitacaoJaPendente(
            com.cernecommerce.core.domain.exception.salao.SolicitacaoJaPendenteException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "SOLICITACAO_JA_PENDENTE", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.salao.SolicitacaoNaoPendenteException.class)
    public ResponseEntity<ApiError> handleSolicitacaoNaoPendente(
            com.cernecommerce.core.domain.exception.salao.SolicitacaoNaoPendenteException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "SOLICITACAO_NAO_PENDENTE", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.salao.EssenciaIndisponivelException.class)
    public ResponseEntity<ApiError> handleEssenciaIndisponivel(
            com.cernecommerce.core.domain.exception.salao.EssenciaIndisponivelException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "ESSENCIA_INDISPONIVEL", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.salao.ClienteNaoIdentificadoException.class)
    public ResponseEntity<ApiError> handleClienteNaoIdentificado(
            com.cernecommerce.core.domain.exception.salao.ClienteNaoIdentificadoException ex, HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "CLIENTE_NAO_IDENTIFICADO", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.salao.ClienteJaCadastradoException.class)
    public ResponseEntity<ApiError> handleClienteJaCadastrado(
            com.cernecommerce.core.domain.exception.salao.ClienteJaCadastradoException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "CLIENTE_JA_CADASTRADO", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.salao.AutoatendimentoDadosInvalidosException.class)
    public ResponseEntity<ApiError> handleAutoatendimentoDadosInvalidos(
            com.cernecommerce.core.domain.exception.salao.AutoatendimentoDadosInvalidosException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "SALAO_DADOS_INVALIDOS", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.salao.MesaOcupadaException.class)
    public ResponseEntity<ApiError> handleMesaOcupada(
            com.cernecommerce.core.domain.exception.salao.MesaOcupadaException ex, HttpServletRequest req) {
        return error(HttpStatus.FORBIDDEN, ex.getMessage(), "MESA_OCUPADA", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.salao.CodigoMesaInvalidoException.class)
    public ResponseEntity<ApiError> handleCodigoMesaInvalido(
            com.cernecommerce.core.domain.exception.salao.CodigoMesaInvalidoException ex, HttpServletRequest req) {
        return error(HttpStatus.FORBIDDEN, ex.getMessage(), "CODIGO_MESA_INVALIDO", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.salao.ConfirmacaoInvalidaException.class)
    public ResponseEntity<ApiError> handleConfirmacaoInvalida(
            com.cernecommerce.core.domain.exception.salao.ConfirmacaoInvalidaException ex, HttpServletRequest req) {
        return error(HttpStatus.FORBIDDEN, ex.getMessage(), "CONFIRMACAO_INVALIDA", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.salao.ConfirmacaoBloqueadaException.class)
    public ResponseEntity<ApiError> handleConfirmacaoBloqueada(
            com.cernecommerce.core.domain.exception.salao.ConfirmacaoBloqueadaException ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header("Retry-After", String.valueOf(ex.retryAfterSeconds()))
                .body(ApiError.of(ex.getMessage(), "CONFIRMACAO_BLOQUEADA", req.getRequestURI(), MDC.get("traceId")));
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.salao.ChamadoJaAbertoException.class)
    public ResponseEntity<ApiError> handleChamadoJaAberto(
            com.cernecommerce.core.domain.exception.salao.ChamadoJaAbertoException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "CHAMADO_JA_ABERTO", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.salao.ChamadoNotFoundException.class)
    public ResponseEntity<ApiError> handleChamadoNotFound(
            com.cernecommerce.core.domain.exception.salao.ChamadoNotFoundException ex, HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "CHAMADO_NOT_FOUND", req);
    }

    // ── PDV-F021 — cardápio de sessão ───────────────────────────────────────────────────────

    @ExceptionHandler(SessionTierNotFoundException.class)
    public ResponseEntity<ApiError> handleSessionTierNotFound(SessionTierNotFoundException ex, HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "SESSION_TIER_NOT_FOUND", req);
    }

    @ExceptionHandler(SessionAssetTypeNotFoundException.class)
    public ResponseEntity<ApiError> handleSessionAssetTypeNotFound(SessionAssetTypeNotFoundException ex,
            HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "SESSION_ASSET_TYPE_NOT_FOUND", req);
    }

    @ExceptionHandler(SessionAssetUnavailableException.class)
    public ResponseEntity<ApiError> handleSessionAssetUnavailable(SessionAssetUnavailableException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "SESSION_ASSET_UNAVAILABLE", req);
    }

    // PDV-F061 — modalidades da sessão e adicional após a entrega.
    @ExceptionHandler(SessionModalityDuploException.class)
    public ResponseEntity<ApiError> handleSessionModalityDuplo(SessionModalityDuploException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "SESSION_MODALITY_DUPLO", req);
    }

    @ExceptionHandler(SessionEssenceNotAllowedException.class)
    public ResponseEntity<ApiError> handleSessionEssenceNotAllowed(SessionEssenceNotAllowedException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "SESSION_ESSENCE_NOT_ALLOWED", req);
    }

    @ExceptionHandler(SessionPromoRequiresOpenPackageException.class)
    public ResponseEntity<ApiError> handleSessionPromoRequiresOpenPackage(SessionPromoRequiresOpenPackageException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "SESSION_PROMO_REQUIRES_OPEN_PACKAGE", req);
    }

    // PDV-F064 — sessão com a essência que o cliente já comprou.
    @ExceptionHandler(SessionCustomerRequiredException.class)
    public ResponseEntity<ApiError> handleSessionCustomerRequired(SessionCustomerRequiredException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "SESSION_CUSTOMER_REQUIRED", req);
    }

    @ExceptionHandler(CustomerPackageInvalidException.class)
    public ResponseEntity<ApiError> handleCustomerPackageInvalid(CustomerPackageInvalidException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "CUSTOMER_PACKAGE_INVALID", req);
    }

    @ExceptionHandler(CustomerPackageExpiredException.class)
    public ResponseEntity<ApiError> handleCustomerPackageExpired(CustomerPackageExpiredException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "CUSTOMER_PACKAGE_EXPIRED", req);
    }

    @ExceptionHandler(CustomerPackageLimitException.class)
    public ResponseEntity<CustomerPackageLimitError> handleCustomerPackageLimit(CustomerPackageLimitException ex,
            HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new CustomerPackageLimitError(ex.getMessage(),
                "CUSTOMER_PACKAGE_LIMIT", Instant.now(), req.getRequestURI(), MDC.get("traceId"), ex.usos(),
                ex.limite()));
    }

    @ExceptionHandler(SessionPromoExcludedException.class)
    public ResponseEntity<ApiError> handleSessionPromoExcluded(SessionPromoExcludedException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "SESSION_PROMO_EXCLUDED", req);
    }

    @ExceptionHandler(SessionCollectedException.class)
    public ResponseEntity<ApiError> handleSessionCollected(SessionCollectedException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "SESSION_COLLECTED", req);
    }

    @ExceptionHandler(SessionAddonNotAfterDeliveryException.class)
    public ResponseEntity<ApiError> handleSessionAddonNotAfterDelivery(SessionAddonNotAfterDeliveryException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "SESSION_ADDON_NOT_AFTER_DELIVERY", req);
    }

    @ExceptionHandler(SessionPackagePaidException.class)
    public ResponseEntity<ApiError> handleSessionPackagePaid(SessionPackagePaidException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "SESSION_PACKAGE_PAID", req);
    }

    @ExceptionHandler(SessionPackagesRequiredException.class)
    public ResponseEntity<ApiError> handleSessionPackagesRequired(SessionPackagesRequiredException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "SESSION_PACKAGES_REQUIRED", req);
    }

    @ExceptionHandler(SessionFlavorNotInPackagesException.class)
    public ResponseEntity<ApiError> handleSessionFlavorNotInPackages(SessionFlavorNotInPackagesException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "SESSION_FLAVOR_NOT_IN_PACKAGES", req);
    }

    @ExceptionHandler(SessionLinkedLineException.class)
    public ResponseEntity<ApiError> handleSessionLinkedLine(SessionLinkedLineException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "SESSION_LINKED_LINE", req);
    }

    @ExceptionHandler(SessionMenuConflictException.class)
    public ResponseEntity<ApiError> handleSessionMenuConflict(SessionMenuConflictException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "SESSION_MENU_CONFLICT", req);
    }

    @ExceptionHandler(NotASessionLineException.class)
    public ResponseEntity<ApiError> handleNotASessionLine(NotASessionLineException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "NOT_A_SESSION_LINE", req);
    }

    /** PDV-F058 — editar sessão entregue ou recolhida. */
    @ExceptionHandler(SessionNotEditableException.class)
    public ResponseEntity<ApiError> handleSessionNotEditable(SessionNotEditableException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "SESSION_NOT_EDITABLE", req);
    }

    /** PDV-F058 — editar sessão já paga mudando o valor. */
    @ExceptionHandler(SessionPaidPriceChangeException.class)
    public ResponseEntity<ApiError> handleSessionPaidPriceChange(SessionPaidPriceChangeException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "SESSION_PAID_PRICE_CHANGE", req);
    }

    /** PDV-F059 — passar para pagar no final a sessão que não aguarda pagamento. */
    @ExceptionHandler(SessionNotAwaitingPaymentException.class)
    public ResponseEntity<ApiError> handleSessionNotAwaitingPayment(SessionNotAwaitingPaymentException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "SESSION_NOT_AWAITING_PAYMENT", req);
    }

    /** PDV-F060 — compra na loja na conta de mesa sem sessão paga no final. */
    @ExceptionHandler(NoPayLaterSessionException.class)
    public ResponseEntity<ApiError> handleNoPayLaterSession(NoPayLaterSessionException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "NO_PAY_LATER_SESSION", req);
    }

    /** PDV-F053 — converter em duplo uma sessão que já tem rosh ligado. */
    @ExceptionHandler(SessionAlreadyDuploException.class)
    public ResponseEntity<ApiError> handleSessionAlreadyDuplo(SessionAlreadyDuploException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "SESSION_ALREADY_DUPLO", req);
    }

    @ExceptionHandler(SessionNotDuploException.class)
    public ResponseEntity<ApiError> handleSessionNotDuplo(SessionNotDuploException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "SESSION_NOT_DUPLO", req);
    }

    @ExceptionHandler(RoshAlreadyStartedException.class)
    public ResponseEntity<ApiError> handleRoshAlreadyStarted(RoshAlreadyStartedException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "ROSH_ALREADY_STARTED", req);
    }

    @ExceptionHandler(RoshAlreadyChargedException.class)
    public ResponseEntity<ApiError> handleRoshAlreadyCharged(RoshAlreadyChargedException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "ROSH_ALREADY_CHARGED", req);
    }

    // ── PDV-F023 — status da sessão e encerramento da mesa ──────────────────────────────────

    @ExceptionHandler(InvalidSessionTransitionException.class)
    public ResponseEntity<ApiError> handleInvalidSessionTransition(InvalidSessionTransitionException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "INVALID_SESSION_TRANSITION", req);
    }

    @ExceptionHandler(SessionNotCollectedException.class)
    public ResponseEntity<ApiError> handleSessionNotCollected(SessionNotCollectedException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "SESSION_NOT_COLLECTED", req);
    }

    @ExceptionHandler(ComandaHasOpenItemsException.class)
    public ResponseEntity<ApiError> handleComandaHasOpenItems(ComandaHasOpenItemsException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "COMANDA_HAS_OPEN_ITEMS", req);
    }

    // ── PDV-F024 — adicionais e mesa sem catálogo ───────────────────────────────────────────

    @ExceptionHandler(SessionAddonNotFoundException.class)
    public ResponseEntity<ApiError> handleSessionAddonNotFound(SessionAddonNotFoundException ex, HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "SESSION_ADDON_NOT_FOUND", req);
    }

    @ExceptionHandler(CatalogItemNotAllowedOnTableException.class)
    public ResponseEntity<ApiError> handleCatalogItemNotAllowedOnTable(CatalogItemNotAllowedOnTableException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "CATALOG_ITEM_NOT_ALLOWED_ON_TABLE", req);
    }

    // ── PDV-F025 — canal/operadora do pagamento ─────────────────────────────────────────────

    @ExceptionHandler(InvalidPaymentChannelException.class)
    public ResponseEntity<ApiError> handleInvalidPaymentChannel(InvalidPaymentChannelException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "INVALID_PAYMENT_CHANNEL", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.pdv.InvalidPaymentMethodException.class)
    public ResponseEntity<ApiError> handleInvalidPaymentMethod(
            com.cernecommerce.core.domain.exception.pdv.InvalidPaymentMethodException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "INVALID_PAYMENT_METHOD", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.pdv.SessionWithdrawalReasonRequiredException.class)
    public ResponseEntity<ApiError> handleSessionWithdrawalReasonRequired(
            com.cernecommerce.core.domain.exception.pdv.SessionWithdrawalReasonRequiredException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "SESSION_WITHDRAWAL_REASON_REQUIRED", req);
    }

    @ExceptionHandler(com.cernecommerce.core.domain.exception.pdv.LinkedSessionStillActiveException.class)
    public ResponseEntity<ApiError> handleLinkedSessionStillActive(
            com.cernecommerce.core.domain.exception.pdv.LinkedSessionStillActiveException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "LINKED_SESSION_STILL_ACTIVE", req);
    }

    @ExceptionHandler(LegacySessionDisabledException.class)
    public ResponseEntity<ApiError> handleLegacySessionDisabled(LegacySessionDisabledException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "LEGACY_SESSION_DISABLED", req);
    }

    @ExceptionHandler(NotAnOpenRoshException.class)
    public ResponseEntity<ApiError> handleNotAnOpenRosh(NotAnOpenRoshException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "NOT_AN_OPEN_ROSH", req);
    }

    /**
     * PDV-C005 — fechamento de caixa com mesa ainda aberta. 409 e não 400: o corpo do request está
     * correto, o que impede é o estado do salão. Única regra do ciclo de caixa que bloqueia em vez
     * de apenas registrar — divergência de contagem é um achado, mesa aberta é uma porta que não
     * dará mais para fechar depois.
     */
    /** PDV-F043 — mesma natureza da mesa aberta: o caixa não fecha com venda offline em revisão. */
    @ExceptionHandler(SessionHasPendingOfflineSalesException.class)
    public ResponseEntity<ApiError> handleSessionHasPendingOfflineSales(SessionHasPendingOfflineSalesException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "SESSION_HAS_PENDING_OFFLINE_SALES", req);
    }

    @ExceptionHandler(OfflinePaymentNotAllowedException.class)
    public ResponseEntity<ApiError> handleOfflinePaymentNotAllowed(OfflinePaymentNotAllowedException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "OFFLINE_PAYMENT_NOT_ALLOWED", req);
    }

    @ExceptionHandler(OfflineSoldAtOutOfWindowException.class)
    public ResponseEntity<ApiError> handleOfflineSoldAtOutOfWindow(OfflineSoldAtOutOfWindowException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "OFFLINE_SOLD_AT_OUT_OF_WINDOW", req);
    }

    @ExceptionHandler(OfflineRejectionNotFoundException.class)
    public ResponseEntity<ApiError> handleOfflineRejectionNotFound(OfflineRejectionNotFoundException ex,
            HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "OFFLINE_REJECTION_NOT_FOUND", req);
    }

    @ExceptionHandler(OfflineRejectionAlreadyResolvedException.class)
    public ResponseEntity<ApiError> handleOfflineRejectionAlreadyResolved(OfflineRejectionAlreadyResolvedException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "OFFLINE_REJECTION_ALREADY_RESOLVED", req);
    }

    /** PDV-C048 — sangria acima do dinheiro esperado na gaveta. */
    @ExceptionHandler(CashWithdrawalExceedsDrawerException.class)
    public ResponseEntity<ApiError> handleCashWithdrawalExceedsDrawer(
            CashWithdrawalExceedsDrawerException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "CASH_WITHDRAWAL_EXCEEDS_DRAWER", req);
    }

    @ExceptionHandler(CashRegisterSessionHasOpenComandasException.class)
    public ResponseEntity<ApiError> handleSessionHasOpenComandas(
            CashRegisterSessionHasOpenComandasException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "SESSION_HAS_OPEN_COMANDAS", req);
    }

    /**
     * PDV-F011 — acréscimo sem {@code PDV_COMANDA_SURCHARGE}. 403 pela simetria com
     * {@code COURTESY_NOT_ALLOWED}: se lançar linha a zero tem dono, subir o preço à mão também tem.
     */
    @ExceptionHandler(ComandaItemNotFoundException.class)
    public ResponseEntity<ApiError> handleComandaItemNotFound(ComandaItemNotFoundException ex,
            HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "COMANDA_ITEM_NOT_FOUND", req);
    }

    /** PDV-F012 — a troca é arrastada; o sabor extra, por ser cobrado, barra a remoção. */
    @ExceptionHandler(LinkedItemIsChargedException.class)
    public ResponseEntity<ApiError> handleLinkedItemIsCharged(LinkedItemIsChargedException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "LINKED_ITEM_IS_CHARGED", req);
    }

    // PDV-F017 — conta dividida. 400 e não 404: a linha pode existir e já estar paga, e "essa já
    // foi" é uma resposta diferente de "não achei".
    @ExceptionHandler(ItemNotOpenInComandaException.class)
    public ResponseEntity<ApiError> handleItemNotOpenInComanda(ItemNotOpenInComandaException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "ITEM_NOT_OPEN_IN_COMANDA", req);
    }

    // 409 como o irmão LINKED_ITEM_IS_CHARGED: não é payload malformado, é uma seleção válida que o
    // estado da comanda recusa — um open rosh e as trocas dele não vão para contas diferentes.
    @ExceptionHandler(LinkedItemMustCloseTogetherException.class)
    public ResponseEntity<ApiError> handleLinkedItemMustCloseTogether(
            LinkedItemMustCloseTogetherException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "LINKED_ITEM_MUST_CLOSE_TOGETHER", req);
    }

    // PDV-F016 — juntar mesas. Os dois são 409: o pedido é bem formado, o estado é que recusa.
    @ExceptionHandler(ComandaPartiallyClosedException.class)
    public ResponseEntity<ApiError> handleComandaPartiallyClosed(ComandaPartiallyClosedException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "COMANDA_PARTIALLY_CLOSED", req);
    }

    /** PDV-F054 — transferência de mesas entre caixas recusada. */
    @ExceptionHandler(ComandaTransferNotAllowedException.class)
    public ResponseEntity<ApiError> handleComandaTransferNotAllowed(ComandaTransferNotAllowedException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "COMANDA_TRANSFER_NOT_ALLOWED", req);
    }

    @ExceptionHandler(ComandaMergeNotAllowedException.class)
    public ResponseEntity<ApiError> handleComandaMergeNotAllowed(ComandaMergeNotAllowedException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "COMANDA_MERGE_NOT_ALLOWED", req);
    }

    /** PDV-F014 — irmão de COURTESY_NOT_ALLOWED e SURCHARGE_NOT_ALLOWED: abater tem dono. */
    @ExceptionHandler(ComandaDiscountNotAllowedException.class)
    public ResponseEntity<ApiError> handleComandaDiscountNotAllowed(ComandaDiscountNotAllowedException ex,
            HttpServletRequest req) {
        return error(HttpStatus.FORBIDDEN, ex.getMessage(), "COMANDA_DISCOUNT_NOT_ALLOWED", req);
    }

    @ExceptionHandler(SurchargeNotAllowedException.class)
    public ResponseEntity<ApiError> handleSurchargeNotAllowed(SurchargeNotAllowedException ex,
            HttpServletRequest req) {
        return error(HttpStatus.FORBIDDEN, ex.getMessage(), "SURCHARGE_NOT_ALLOWED", req);
    }

    /** PDV-F011 — acréscimo numa linha que o cliente não paga. Contradição, não caso de borda. */
    @ExceptionHandler(SurchargeOnCourtesyException.class)
    public ResponseEntity<ApiError> handleSurchargeOnCourtesy(SurchargeOnCourtesyException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "SURCHARGE_ON_COURTESY", req);
    }

    /**
     * PDV-F011 — acréscimo fora de {@code OPEN_ROSH}. Nos demais modos a diferença do sabor caro já
     * mora no {@code pricing} da variante, e aceitar aqui criaria dois lugares para o mesmo preço.
     */
    @ExceptionHandler(SurchargeNotApplicableException.class)
    public ResponseEntity<ApiError> handleSurchargeNotApplicable(SurchargeNotApplicableException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "SURCHARGE_NOT_APPLICABLE", req);
    }

    /** PDV-F011 — acréscimo negativo, que seria um desconto entrando pela porta errada. */
    @ExceptionHandler(SurchargeInvalidException.class)
    public ResponseEntity<ApiError> handleSurchargeInvalid(SurchargeInvalidException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "SURCHARGE_INVALID", req);
    }

    /** PDV-F011 — nota acima do limite. Recusa em vez de truncar, para o operador saber. */
    @ExceptionHandler(NotesTooLongException.class)
    public ResponseEntity<ApiError> handleNotesTooLong(NotesTooLongException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "NOTES_TOO_LONG", req);
    }

    // PDV-C031 — erros da sessão do cardápio com código próprio, em vez do 400 genérico.
    @ExceptionHandler(SessionEssenceRequiredException.class)
    public ResponseEntity<ApiError> handleSessionEssenceRequired(SessionEssenceRequiredException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "SESSION_ESSENCE_REQUIRED", req);
    }

    @ExceptionHandler(SessionEssenceSkuRequiredException.class)
    public ResponseEntity<ApiError> handleSessionEssenceSkuRequired(SessionEssenceSkuRequiredException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "SESSION_ESSENCE_SKU_REQUIRED", req);
    }

    @ExceptionHandler(SessionTierRequiredException.class)
    public ResponseEntity<ApiError> handleSessionTierRequired(SessionTierRequiredException ex,
            HttpServletRequest req) {
        log.info("Sessão sem faixa: sku={}", ex.sku());
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "SESSION_TIER_REQUIRED", req);
    }

    @ExceptionHandler(SameFlavorMixException.class)
    public ResponseEntity<ApiError> handleSameFlavorMix(SameFlavorMixException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "SAME_FLAVOR_MIX", req);
    }

    @ExceptionHandler(SessionNotPaidForCollectException.class)
    public ResponseEntity<ApiError> handleSessionNotPaidForCollect(SessionNotPaidForCollectException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "SESSION_NOT_PAID_FOR_COLLECT", req);
    }

    // ── PDV-F044 — sabor do 2º rosh escolhido na hora de consumir ───────────────────────────

    @ExceptionHandler(ItemNotRoshExtraException.class)
    public ResponseEntity<ApiError> handleItemNotRoshExtra(ItemNotRoshExtraException ex, HttpServletRequest req) {
        return error(HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage(), "ITEM_NOT_ROSH_EXTRA", req);
    }

    @ExceptionHandler(RoshFlavorNotPendingException.class)
    public ResponseEntity<ApiError> handleRoshFlavorNotPending(RoshFlavorNotPendingException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "ROSH_FLAVOR_NOT_PENDING", req);
    }

    @ExceptionHandler(CashSessionWarehouseMismatchException.class)
    public ResponseEntity<ApiError> handleCashSessionWarehouseMismatch(CashSessionWarehouseMismatchException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "WAREHOUSE_MISMATCH", req);
    }

    @ExceptionHandler(RoshFlavorPendingException.class)
    public ResponseEntity<ApiError> handleRoshFlavorPending(RoshFlavorPendingException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "ROSH_FLAVOR_PENDING", req);
    }

    @ExceptionHandler(SessionNotPaidException.class)
    public ResponseEntity<ApiError> handleSessionNotPaid(SessionNotPaidException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "SESSION_NOT_PAID", req);
    }

    @ExceptionHandler(MenuSessionNotAllowedOnItemsException.class)
    public ResponseEntity<ApiError> handleMenuSessionNotAllowedOnItems(MenuSessionNotAllowedOnItemsException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "MENU_SESSION_NOT_ALLOWED_ON_ITEMS", req);
    }

    /** PDV-F010 — SKU sem disponibilidade para mesa lançado numa comanda. */
    @ExceptionHandler(NotAvailableForTableException.class)
    public ResponseEntity<ApiError> handleNotAvailableForTable(NotAvailableForTableException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "NOT_AVAILABLE_FOR_TABLE", req);
    }

    /**
     * PDV-F004: 409 e não 400 — a requisição está bem formada, o que impede a venda é o estado do
     * cadastro. Mesma família de {@code PRODUCT_INACTIVE}.
     */
    @ExceptionHandler(ProductNotPricedException.class)
    public ResponseEntity<ApiError> handleProductNotPriced(ProductNotPricedException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "PRODUCT_NOT_PRICED", req);
    }

    @ExceptionHandler(DiscountLimitExceededException.class)
    public ResponseEntity<ApiError> handleDiscountLimit(DiscountLimitExceededException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "DISCOUNT_LIMIT_EXCEEDED", req);
    }

    /**
     * Desconto do chefe e resgate de cashback na mesma venda/fechamento: é um ou outro, nunca os dois.
     * 409 como {@code DISCOUNT_LIMIT_EXCEEDED} — o corpo é válido, o que conflita é a regra comercial.
     */
    @ExceptionHandler(com.cernecommerce.core.domain.exception.pedido.BenefitConflictException.class)
    public ResponseEntity<ApiError> handleBenefitConflict(
            com.cernecommerce.core.domain.exception.pedido.BenefitConflictException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "BENEFIT_CONFLICT", req);
    }

    /**
     * PDV-C016: mesma família de DISCOUNT_LIMIT_EXCEEDED — o valor é sintaticamente válido e
     * conflita com o estado do agregado (a conta), não com o formato. 409, como o teto.
     */
    @ExceptionHandler(DiscountExceedsBillException.class)
    public ResponseEntity<ApiError> handleDiscountExceedsBill(DiscountExceedsBillException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "DISCOUNT_EXCEEDS_BILL", req);
    }

    /** PDV-C016: desconto de linha acima do bruto dela. Mesma família, mesmo 409. */
    @ExceptionHandler(ItemDiscountExceedsGrossException.class)
    public ResponseEntity<ApiError> handleItemDiscountExceedsGross(ItemDiscountExceedsGrossException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "ITEM_DISCOUNT_EXCEEDS_GROSS", req);
    }

    /** PDV-F006: mesma família de INSUFFICIENT_STOCK — o request está bem formado, faltou dinheiro. */
    @ExceptionHandler(InsufficientPaymentException.class)
    public ResponseEntity<ApiError> handleInsufficientPayment(InsufficientPaymentException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "INSUFFICIENT_PAYMENT", req);
    }

    /**
     * PDV-C015: o excedente é do cliente, não do servidor — 400, como INSUFFICIENT_PAYMENT, que é
     * o mesmo erro pelo outro lado. Não é 409: não há regra de negócio em conflito, o valor
     * simplesmente não pode ser representado neste canal.
     */
    @ExceptionHandler(ChangeNotSupportedException.class)
    public ResponseEntity<ApiError> handleChangeNotSupported(ChangeNotSupportedException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "CHANGE_NOT_SUPPORTED", req);
    }

    /** PDV-F006: mesma família de DISCOUNT_LIMIT_EXCEEDED — conflita com uma regra de negócio, não é malformado. */
    @ExceptionHandler(PaymentExceedsOrderTotalException.class)
    public ResponseEntity<ApiError> handlePaymentExceedsOrderTotal(PaymentExceedsOrderTotalException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "PAYMENT_EXCEEDS_ORDER_TOTAL", req);
    }

    /**
     * ECM-F004: falha ao falar com o gateway externo. 502 aqui é o default (usado pelo checkout);
     * o webhook mapeia esta mesma exceção para 400 localmente, porque o InfinitePay usa 400 como
     * gatilho de nova tentativa — ver {@code PaymentWebhookController}.
     */
    @ExceptionHandler(PaymentGatewayException.class)
    public ResponseEntity<ApiError> handlePaymentGatewayError(PaymentGatewayException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_GATEWAY, ex.getMessage(), "PAYMENT_GATEWAY_ERROR", req);
    }

    @ExceptionHandler(InvalidOrderStatusTransitionException.class)
    public ResponseEntity<ApiError> handleInvalidOrderStatusTransition(InvalidOrderStatusTransitionException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "INVALID_STATUS_TRANSITION", req);
    }

    @ExceptionHandler(InvalidReportPeriodException.class)
    public ResponseEntity<ApiError> handleInvalidReportPeriod(InvalidReportPeriodException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "INVALID_REPORT_PERIOD", req);
    }

    @ExceptionHandler(CashFlowEntryNotFoundException.class)
    public ResponseEntity<ApiError> handleCashFlowEntryNotFound(CashFlowEntryNotFoundException ex,
            HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "CASH_FLOW_ENTRY_NOT_FOUND", req);
    }

    // Nome igual ao de pedido.InvalidReportPeriodException (já importado acima) — qualificado
    // por extenso para evitar colisão, mesmo padrão de NoResourceFoundException logo abaixo.
    @ExceptionHandler(com.cernecommerce.core.domain.exception.financeiro.InvalidReportPeriodException.class)
    public ResponseEntity<ApiError> handleInvalidFinanceiroReportPeriod(
            com.cernecommerce.core.domain.exception.financeiro.InvalidReportPeriodException ex,
            HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "INVALID_REPORT_PERIOD", req);
    }

    @ExceptionHandler(org.springframework.web.servlet.resource.NoResourceFoundException.class)
    public ResponseEntity<ApiError> handleNoResource(HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, "Recurso não encontrado", "NOT_FOUND", req);
    }

    /**
     * Rede de segurança para violação de constraint que escape das checagens de aplicação —
     * tipicamente uma corrida entre duas requisições que passaram na mesma validação antes de
     * qualquer uma gravar (ex.: a primeira movimentação simultânea do mesmo par SKU/depósito,
     * que colide em {@code uk_stock_balance_sku_warehouse}). É conflito de concorrência, não erro
     * do servidor, então responde 409. A mensagem é genérica de propósito: o texto do driver
     * expõe nome de tabela, de constraint e valores da linha.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiError> handleDataIntegrityViolation(DataIntegrityViolationException ex,
            HttpServletRequest req) {
        log.warn("Violação de integridade em {}", req.getRequestURI(), ex);
        // PLAT-C055: a corrida entre o findByUsername/findByEmail e o INSERT de usuário cai aqui.
        // Para o cliente é o mesmo "já existe" das checagens de aplicação — só o nome da
        // constraint é lido, nunca o texto do driver.
        String constraint = constraintName(ex);
        if (constraint.contains("uk_user_username")) {
            return error(HttpStatus.CONFLICT, "Username já existe", "USERNAME_ALREADY_EXISTS", req);
        }
        if (constraint.contains("uk_user_email")) {
            return error(HttpStatus.CONFLICT, "Email já existe", "EMAIL_ALREADY_EXISTS", req);
        }
        // PLAT-F005: dois vínculos simultâneos do mesmo cliente passam juntos pelo findByCustomerId.
        if (constraint.contains("uk_users_customer_id")) {
            return error(HttpStatus.CONFLICT, "Este cliente já está vinculado a outro usuário",
                    "CUSTOMER_ALREADY_LINKED", req);
        }
        // EST-F033: dois cadastros simultâneos da mesma lata passam juntos pelo findOpen e o
        // segundo colide no índice parcial da V124 — é o mesmo "já existe lata aberta".
        // PDV-F043: dois envios simultâneos da mesma venda — o segundo colide na chave do caixa. O
        // cliente consulta a venda de novo e encontra a que entrou.
        if (constraint.contains("uk_sales_order_client_sale_id")) {
            return error(HttpStatus.CONFLICT, "Esta venda já foi registrada", "DUPLICATE_CLIENT_SALE", req);
        }
        // Dois "criar depósito do Salão" simultâneos: o segundo colide no índice parcial da V157.
        if (constraint.contains("uk_warehouse_salao_ativo")) {
            return error(HttpStatus.CONFLICT, "Já existe um depósito do Salão ativo",
                    "WAREHOUSE_SALAO_ALREADY_EXISTS", req);
        }
        if (constraint.contains("uk_open_package_sku_warehouse_open")) {
            return error(HttpStatus.CONFLICT, "Já existe lata aberta deste SKU no depósito",
                    "OPEN_PACKAGE_ALREADY_OPEN", req);
        }
        return error(HttpStatus.CONFLICT, "A operação conflita com um registro já existente, tente novamente",
                "DATA_INTEGRITY_VIOLATION", req);
    }

    private static String constraintName(Throwable ex) {
        for (Throwable t = ex; t != null && t.getCause() != t; t = t.getCause()) {
            if (t instanceof org.hibernate.exception.ConstraintViolationException cve
                    && cve.getConstraintName() != null) {
                return cve.getConstraintName().toLowerCase(java.util.Locale.ROOT);
            }
        }
        return "";
    }

    @ExceptionHandler(CustomerAlreadyLinkedException.class)
    public ResponseEntity<ApiError> handleCustomerAlreadyLinked(CustomerAlreadyLinkedException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), "CUSTOMER_ALREADY_LINKED", req);
    }

    @ExceptionHandler(CustomerAccountLinkImmutableException.class)
    public ResponseEntity<ApiError> handleCustomerAccountLinkImmutable(CustomerAccountLinkImmutableException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, "Conta de cliente da loja não troca de cliente",
                "CUSTOMER_ACCOUNT_LINK_IMMUTABLE", req);
    }

    @ExceptionHandler(CustomerAccountRolesImmutableException.class)
    public ResponseEntity<ApiError> handleCustomerAccountRolesImmutable(CustomerAccountRolesImmutableException ex,
            HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, "Conta de cliente da loja não tem roles administráveis",
                "CUSTOMER_ACCOUNT_ROLES_IMMUTABLE", req);
    }

    /**
     * PLAT-C049 — método HTTP não suportado é erro <b>do cliente</b>, e sem este handler caía no
     * catch-all de {@link Exception}: {@code POST /compras/suppliers} numa rota que só tem
     * {@code GET} respondia <b>500 INTERNAL_ERROR</b> com stacktrace em {@code log.error}. Isso conta
     * erro de cliente como falha de servidor no monitoramento e manda quem investiga caçar defeito
     * onde não há. Mesmo motivo pelo qual {@code HandlerMethodValidationException} e
     * {@code MissingServletRequestParameterException} ganharam handler acima.
     *
     * <p>O header {@code Allow} vai junto porque é o que a especificação de HTTP exige de um 405 —
     * e é o que diz ao cliente qual é o método certo, em vez de deixá-lo adivinhar.</p>
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiError> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex,
            HttpServletRequest req) {
        log.warn("Método {} não suportado em {}", ex.getMethod(), req.getRequestURI());
        String[] supported = ex.getSupportedMethods();
        String message = "Método " + ex.getMethod() + " não é suportado neste recurso"
                + (supported == null || supported.length == 0
                        ? "" : ". Métodos aceitos: " + String.join(", ", supported));
        ResponseEntity.BodyBuilder builder = ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED);
        if (supported != null && supported.length > 0) {
            builder.header(HttpHeaders.ALLOW, String.join(", ", supported));
        }
        return builder.body(ApiError.of(message, "METHOD_NOT_ALLOWED", req.getRequestURI(),
                MDC.get("traceId")));
    }

    /**
     * Vizinhos do 405 que caíam no mesmo buraco: {@code Content-Type} que o endpoint não consome
     * (415) e {@code Accept} que ele não produz (406). Os três são erro de cliente e viravam 500.
     */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiError> handleMediaTypeNotSupported(HttpMediaTypeNotSupportedException ex,
            HttpServletRequest req) {
        log.warn("Content-Type não suportado em {}: {}", req.getRequestURI(), ex.getContentType());
        return error(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                "Formato de conteúdo não suportado neste recurso", "UNSUPPORTED_MEDIA_TYPE", req);
    }

    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    public ResponseEntity<ApiError> handleMediaTypeNotAcceptable(HttpMediaTypeNotAcceptableException ex,
            HttpServletRequest req) {
        log.warn("Accept não atendido em {}", req.getRequestURI());
        return error(HttpStatus.NOT_ACCEPTABLE,
                "Nenhum dos formatos aceitos pelo cliente é produzido por este recurso",
                "NOT_ACCEPTABLE", req);
    }

    /**
     * Fim normal de um stream SSE, não defeito: o prazo do emitter venceu
     * ({@code GET /notifications/stream} dura 30 min) ou o cliente desconectou (Broken pipe).
     *
     * <p>Sem handler próprio caíam em {@link #handleUnexpected}: centenas de ERROR e de alertas por
     * dia, e a tentativa de devolver {@code ApiError} em JSON numa resposta
     * {@code text/event-stream} gerava um segundo erro, {@code HttpMediaTypeNotAcceptableException},
     * e um 503. Por isso <b>não escrevem corpo</b> (retorno {@code void}: nada a negociar), não
     * passam de DEBUG e não chamam {@code alertDevs}.</p>
     *
     * <p>O Spring escolhe o handler do tipo mais específico, então estes ganham do de
     * {@link Exception} sem depender da ordem de declaração.</p>
     */
    @ExceptionHandler(AsyncRequestTimeoutException.class)
    public void handleAsyncRequestTimeout(AsyncRequestTimeoutException ex, HttpServletRequest req) {
        log.debug("Stream assíncrono encerrado por prazo em {}", req.getRequestURI());
    }

    @ExceptionHandler(AsyncRequestNotUsableException.class)
    public void handleAsyncRequestNotUsable(AsyncRequestNotUsableException ex, HttpServletRequest req) {
        log.debug("Cliente desconectou do stream em {}: {}", req.getRequestURI(), ex.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpected(Exception ex, HttpServletRequest req) {
        log.error("Unhandled exception", ex);
        alertDevs(ex, req);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno inesperado", "INTERNAL_ERROR", req);
    }

    /**
     * Erro 500 vai para os devs. A chave de agrupamento é exceção + rota + ponto de origem: o mesmo
     * bug numa rota quente vira um e-mail a cada 15 minutos, não um por requisição.
     */
    private void alertDevs(Exception ex, HttpServletRequest req) {
        if (devAlerts == null) {
            return;
        }
        try {
            StackTraceElement origin = ex.getStackTrace().length > 0 ? ex.getStackTrace()[0] : null;
            String route = req.getMethod() + " " + req.getRequestURI();
            Map<String, String> details = new LinkedHashMap<>();
            details.put("Rota", route);
            details.put("Exceção", ex.getClass().getName());
            details.put("Mensagem", String.valueOf(ex.getMessage()));
            details.put("Origem", origin == null ? "—" : origin.toString());
            details.put("Usuário", req.getUserPrincipal() == null ? "anônimo" : req.getUserPrincipal().getName());
            details.put("traceId", String.valueOf(MDC.get("traceId")));
            devAlerts.alert("erro-500", ex.getClass().getName() + "|" + route + "|" + origin,
                    "Erro 500 em " + route, details);
        } catch (Exception ignored) {
            // O alerta nunca pode mudar a resposta de erro.
        }
    }

    // Resgate de cashback fora das regras (saldo, mínimo, teto, cliente sem CPF, offline). O code
    // diz qual regra falhou.
    @ExceptionHandler(com.cernecommerce.core.domain.exception.cashback.CashbackRedemptionNotAllowedException.class)
    public ResponseEntity<ApiError> handleCashbackRedemptionNotAllowed(
            com.cernecommerce.core.domain.exception.cashback.CashbackRedemptionNotAllowedException ex,
            HttpServletRequest req) {
        return error(HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage(), ex.code(), req);
    }

    private ResponseEntity<ApiError> error(HttpStatus status, String message, String code, HttpServletRequest req) {
        return ResponseEntity.status(status)
                .body(ApiError.of(message, code, req.getRequestURI(), MDC.get("traceId")));
    }
}
