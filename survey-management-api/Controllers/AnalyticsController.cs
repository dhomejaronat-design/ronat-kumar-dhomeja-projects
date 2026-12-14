using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using SurveyAPI.Data;

namespace SurveyAPI.Controllers
{
    [ApiController]
    [Route("api/[controller]")]
    public class AnalyticsController : ControllerBase
    {
        private readonly AppDbContext _context;

        public AnalyticsController(AppDbContext context)
        {
            _context = context;
        }

        [HttpGet("survey/{surveyId}")]
        public async Task<IActionResult> GetSurveyAnalytics(int surveyId)
        {
            var surveyExists = await _context.Surveys.AnyAsync(s => s.Id == surveyId);
            if (!surveyExists)
            {
                return NotFound(new { message = "Survey not found." });
            }

            var totalResponses = await _context.Responses.CountAsync(r => r.SurveyId == surveyId);

            var surveyQuestionIds = await _context.Questions
                .Where(q => q.SurveyId == surveyId)
                .Select(q => q.Id)
                .ToListAsync();

            var totalQuestions = surveyQuestionIds.Count;

            double completionRate = 0;

            if (totalResponses > 0 && totalQuestions > 0)
            {
                var totalAnswers = await _context.Answers
                    .CountAsync(a => surveyQuestionIds.Contains(a.QuestionId));

                completionRate = (double)totalAnswers / (totalResponses * totalQuestions) * 100.0;
            }

            var ratingQuestionIds = await _context.Questions
                .Where(q => q.SurveyId == surveyId && q.QuestionType == "Rating")
                .Select(q => q.Id)
                .ToListAsync();

            double averageRating = 0;

            if (ratingQuestionIds.Any())
            {
                var ratingAnswers = await _context.Answers
                    .Where(a => ratingQuestionIds.Contains(a.QuestionId) && a.AnswerText != null)
                    .Select(a => a.AnswerText)
                    .ToListAsync();

                var numericRatings = ratingAnswers
                    .Where(a => int.TryParse(a, out _))
                    .Select(int.Parse)
                    .ToList();

                if (numericRatings.Any())
                {
                    averageRating = numericRatings.Average();
                }
            }

            return Ok(new
            {
                surveyId,
                totalResponses,
                totalQuestions,
                completionRate,
                averageRating
            });
        }

        [HttpGet("survey/{surveyId}/questions")]
        public async Task<IActionResult> GetQuestionWiseAnalytics(int surveyId)
        {
            var questions = await _context.Questions
                .Where(q => q.SurveyId == surveyId)
                .Include(q => q.QuestionOptions)
                .ToListAsync();

            var result = new List<object>();

            foreach (var question in questions)
            {
                if (question.QuestionType == "MultipleChoice" || question.QuestionType == "YesNo")
                {
                    var optionStats = new List<object>();

                    foreach (var option in question.QuestionOptions)
                    {
                        var count = await _context.Answers
                            .CountAsync(a => a.QuestionId == question.Id && a.SelectedOptionId == option.Id);

                        optionStats.Add(new
                        {
                            optionId = option.Id,
                            optionText = option.OptionText,
                            count
                        });
                    }

                    result.Add(new
                    {
                        questionId = question.Id,
                        questionText = question.QuestionText,
                        questionType = question.QuestionType,
                        options = optionStats
                    });
                }
                else if (question.QuestionType == "Rating")
                {
                    var ratingAnswers = await _context.Answers
                        .Where(a => a.QuestionId == question.Id && a.AnswerText != null)
                        .Select(a => a.AnswerText)
                        .ToListAsync();

                    var numericRatings = ratingAnswers
                        .Where(a => int.TryParse(a, out _))
                        .Select(int.Parse)
                        .ToList();

                    result.Add(new
                    {
                        questionId = question.Id,
                        questionText = question.QuestionText,
                        questionType = question.QuestionType,
                        averageScore = numericRatings.Any() ? numericRatings.Average() : 0
                    });
                }
                else
                {
                    var textAnswers = await _context.Answers
                        .Where(a => a.QuestionId == question.Id)
                        .Select(a => a.AnswerText)
                        .ToListAsync();

                    result.Add(new
                    {
                        questionId = question.Id,
                        questionText = question.QuestionText,
                        questionType = question.QuestionType,
                        answers = textAnswers
                    });
                }
            }

            return Ok(result);
        }
    }
}