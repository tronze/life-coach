from drf_spectacular.utils import OpenApiExample

UNAUTHORIZED_EXAMPLE = OpenApiExample(
    "Unauthorized",
    value={"detail": "Authentication credentials were not provided."},
    response_only=True,
    status_codes=["401"],
)
