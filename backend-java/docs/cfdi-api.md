# CFDI Audit API (Initial Slice)

This slice accepts CFDI identifiers and normalized invoice fields, queries the SAT SOAP service, and stores an audit job with one result per UUID.

## Create an Audit

`POST /api/v1/cfdi/audits`

The request accepts 1 to 20 invoices. UUIDs in one request must be unique. For compatibility, the wrapper key `items` is also accepted as an alias for `invoices`; `uuid` aliases `cfdiUuid`, and `tieneComplementoPago` aliases `hasPaymentComplement`.

```json
{
  "invoices": [
    {
      "cfdiUuid": "f18acb7e-78c1-4f3d-b8bd-9bd87f1374c4",
      "rfcEmisor": "AAA010101AAA",
      "rfcReceptor": "XAXX010101000",
      "total": 123.45,
      "metodoPago": "PPD",
      "hasPaymentComplement": false
    }
  ]
}
```

Example with curl:

```sh
curl -sS -X POST http://localhost:8080/api/v1/cfdi/audits \
  -H 'Content-Type: application/json' \
  -d '{"invoices":[{"cfdiUuid":"f18acb7e-78c1-4f3d-b8bd-9bd87f1374c4","rfcEmisor":"AAA010101AAA","rfcReceptor":"XAXX010101000","total":123.45,"metodoPago":"PPD","hasPaymentComplement":false}]}'
```

The result includes the job status and, for each invoice, `codigoEstatus`, `estado`, `esCancelable`, and `estatusCancelacion` as returned by SAT. A SOAP failure is stored on that item and does not discard other results in the same request.

## Create an Audit from XML

`POST /api/v1/cfdi/audits/xml` accepts one CFDI 3.3 or 4.0 XML as multipart field `file`. It extracts the UUID from the fiscal stamp, issuer and receiver RFCs, total, payment method, and CFDI type. Only income (`I`) and credit-note (`E`) documents are accepted by this individual-file endpoint; files are limited to 5 MB.

```sh
curl -sS -X POST http://localhost:8080/api/v1/cfdi/audits/xml \
  -F 'file=@invoice.xml;type=application/xml'
```

For `PUE`, payment-complement presence is recorded as not applicable. For `PPD`, a single invoice XML cannot establish whether a separate payment CFDI exists, so `hasPaymentComplement` and `paymentComplementMissing` are `null` (undetermined). Detecting payment CFDIs and their `DoctoRelacionado` UUIDs requires uploading a related XML set or ZIP, which is not supported yet.

## Read an Audit

`GET /api/v1/cfdi/audits/{jobId}` returns the persisted job and its invoice results.

## PPD Finding

`paymentComplementMissing` is true when `metodoPago` is `PPD` and the submitted `hasPaymentComplement` value is false. This is an informational finding, not a declaration that the payment is overdue. The first slice does not upload or parse XML/ZIP; callers currently provide normalized values and complement presence.

## Scope and Operations

- SAT endpoint defaults to `https://consultaqr.facturaelectronica.sat.gob.mx/ConsultaCFDIService.svc`; override with `SAT_CFDI_SOAP_URL` only for a controlled test endpoint.
- SOAP timeout defaults to 15 seconds and can be changed with `SAT_CFDI_TIMEOUT` using an ISO-8601 duration.
- Requests run synchronously, one invoice at a time, with a maximum of 20 invoices.
- These endpoints have no authentication in this slice. Keep the service on a trusted network until administrative authentication and authorization are added.