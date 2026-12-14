namespace SurveyAPI.DTOs
{
    public class ResponseSubmitDto
    {
        public int SurveyId { get; set; }
        public string? ParticipantName { get; set; }
        public string? ParticipantEmail { get; set; }
        public List<AnswerSubmitDto> Answers { get; set; } = new();
    }

    public class AnswerSubmitDto
    {
        public int QuestionId { get; set; }
        public string? AnswerText { get; set; }
        public int? SelectedOptionId { get; set; }
    }
}