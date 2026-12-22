from typing import Literal

from pydantic import BaseModel, Field


class AssistantChatTurn(BaseModel):
    role: Literal["user", "assistant"]
    content: str = Field(min_length=1, max_length=2000)


class AssistantChatRequest(BaseModel):
    message: str = Field(min_length=1, max_length=4000)
    history: list[AssistantChatTurn] = Field(default_factory=list, max_length=20)
