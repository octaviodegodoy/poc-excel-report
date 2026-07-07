package br.com.vivo.ingestao.api;

import br.com.vivo.ingestao.api.dto.ImportacaoResult;
import br.com.vivo.ingestao.service.HeaderValidationException;
import br.com.vivo.ingestao.service.NetflixIngestaoService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/ingestao")
public class IngestaoController {

    private static final Pattern PERIODO = Pattern.compile("^[0-9]{4}-[0-9]{2}$");

    private final NetflixIngestaoService service;

    public IngestaoController(NetflixIngestaoService service) {
        this.service = service;
    }

    @PostMapping("/importar")
    @CrossOrigin(origins = "${app.cors.allowed-origins}")
    public ResponseEntity<?> importar(
            @RequestParam("file") MultipartFile file,
            @RequestParam("periodo_referencia") String periodoReferencia) {

        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("mensagem", "Arquivo CSV obrigatorio"));
        }
        if (periodoReferencia == null || !PERIODO.matcher(periodoReferencia).matches()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("mensagem", "periodo_referencia deve estar no formato YYYY-MM"));
        }

        try {
            ImportacaoResult resultado = service.importar(file, periodoReferencia);
            return ResponseEntity.ok(resultado);
        } catch (HeaderValidationException e) {
            return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                    .body(Map.of("mensagem", e.getMessage(), "status", "CARGA_MAL_SUCEDIDA"));
        }
    }

    /**
     * Download do CSV de registros com erro gerado durante a última importação.
     * A URL é retornada no campo {@code csvErrosUrl} do resultado de {@code /importar}.
     */
    @GetMapping("/erros/{csvId}")
    @CrossOrigin(origins = "${app.cors.allowed-origins}")
    public ResponseEntity<byte[]> downloadCsvErros(@PathVariable String csvId) {
        byte[] conteudo = service.obterCsvErros(csvId);
        if (conteudo == null) {
            return ResponseEntity.notFound().build();
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/csv; charset=UTF-8"));
        headers.setContentDisposition(
                ContentDisposition.attachment().filename("erros_" + csvId + ".csv").build());

        return ResponseEntity.ok().headers(headers).body(conteudo);
    }
}
