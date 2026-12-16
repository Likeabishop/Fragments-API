package xyz.justkarabo.fragments.journal;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import java.math.BigDecimal;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class CloudinaryStorageService {

    private static final String FOLDER = "fragments/journal";

    private final Cloudinary cloudinary;

    public CloudinaryStorageService(Cloudinary cloudinary) {
        this.cloudinary = cloudinary;
    }

    public CloudinaryUploadResult upload(
            byte[] file,
            String publicId,
            MediaKind kind) {

        String resourceType = resourceType(kind);

        try {
            Map<?, ?> result = cloudinary.uploader().upload(
                    file,
                    ObjectUtils.asMap(
                            "folder", FOLDER,
                            "public_id", publicId,
                            "resource_type", resourceType,
                            "overwrite", false,
                            "unique_filename", false
                    )
            );

            Object duration = result.get("duration");

            return new CloudinaryUploadResult(
                    String.valueOf(result.get("public_id")),
                    String.valueOf(result.get("resource_type")),
                    String.valueOf(result.get("secure_url")),
                    (String) result.get("format"),
                    ((Number) result.get("bytes")).longValue(),
                    duration instanceof Number number
                            ? BigDecimal.valueOf(number.doubleValue())
                            : null
            );

        } catch (Exception ex) {
            throw new IllegalStateException(
                    "Cloudinary upload failed.",
                    ex
            );
        }
    }

    public void delete(String publicId, String resourceType) {
        try {
            Map<?, ?> result = cloudinary.uploader().destroy(
                    publicId,
                    ObjectUtils.asMap(
                            "resource_type", resourceType,
                            "invalidate", true
                    )
            );

            if (!"ok".equals(result.get("result"))
                    && !"not found".equals(result.get("result"))) {
                throw new IllegalStateException(
                        "Cloudinary did not confirm asset deletion."
                );
            }

        } catch (Exception ex) {
            throw new IllegalStateException(
                    "Cloudinary deletion failed.",
                    ex
            );
        }
    }

    private String resourceType(MediaKind kind) {
        return switch (kind) {
            case IMAGE -> "image";
            case VIDEO, AUDIO -> "video";
        };
    }
}
